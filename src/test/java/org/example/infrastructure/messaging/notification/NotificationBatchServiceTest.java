package org.example.infrastructure.messaging.notification;

import org.example.domain.User;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import java.util.concurrent.ConcurrentLinkedQueue;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class NotificationBatchServiceTest {
    private final NotificationBatchService batchService = new NotificationBatchService();

    @Test
    void propagatesMdcToEveryWorkerAndPreservesCallerContext() throws InterruptedException {
        List<User> users = IntStream.range(0, 12)
                .mapToObj(i -> new User("User " + i, "mdc" + i + "@example.com"))
                .toList();
        NotificationService notificationService = mock(NotificationService.class);
        ConcurrentLinkedQueue<String> observed = new ConcurrentLinkedQueue<>();
        doAnswer(invocation -> {
            observed.add(String.valueOf(MDC.get("requestId")));
            MDC.put("requestId", "worker-change");
            return null;
        }).when(notificationService).send(any(User.class));

        MDC.put("requestId", "batch-request");
        try {
            batchService.sendNotifications(users, notificationService);
            assertEquals(12, observed.size());
            assertTrue(observed.stream().allMatch("batch-request"::equals));
            assertEquals("batch-request", MDC.get("requestId"));
        } finally {
            MDC.clear();
        }
    }

    @Test
    void limitsConcurrentSendsToFiveAndWaitsForCompletion() throws Exception {
        List<User> users = IntStream.range(0, 12)
                .mapToObj(index -> new User("User " + index, "user" + index + "@example.com"))
                .toList();
        NotificationService notificationService = mock(NotificationService.class);
        CountDownLatch firstFiveStarted = new CountDownLatch(5);
        CountDownLatch release = new CountDownLatch(1);
        AtomicInteger active = new AtomicInteger();
        AtomicInteger maximumActive = new AtomicInteger();
        AtomicInteger sent = new AtomicInteger();

        doAnswer(invocation -> {
            int current = active.incrementAndGet();
            maximumActive.accumulateAndGet(current, Math::max);
            firstFiveStarted.countDown();
            try {
                if (!release.await(10, TimeUnit.SECONDS)) {
                    throw new IllegalStateException("Timed out waiting to release notifications");
                }
                sent.incrementAndGet();
            } finally {
                active.decrementAndGet();
            }
            return null;
        }).when(notificationService).send(any(User.class));

        ExecutorService caller = Executors.newSingleThreadExecutor();
        try {
            Future<?> batch = caller.submit(() -> {
                batchService.sendNotifications(users, notificationService);
                return null;
            });

            assertTrue(firstFiveStarted.await(10, TimeUnit.SECONDS));
            assertEquals(5, active.get());
            release.countDown();

            batch.get(10, TimeUnit.SECONDS);
            assertEquals(12, sent.get());
            assertEquals(5, maximumActive.get());
        } finally {
            release.countDown();
            caller.shutdownNow();
            assertTrue(caller.awaitTermination(10, TimeUnit.SECONDS));
        }
    }

    @Test
    void continuesAfterOneNotificationFails() throws InterruptedException {
        User first = new User("First", "first@example.com");
        User second = new User("Second", "second@example.com");
        User third = new User("Third", "third@example.com");
        NotificationService notificationService = mock(NotificationService.class);

        doAnswer(invocation -> {
            User user = invocation.getArgument(0);
            if (user.equals(second)) {
                throw new IllegalStateException("Delivery failed");
            }
            return null;
        }).when(notificationService).send(any(User.class));

        batchService.sendNotifications(List.of(first, second, third), notificationService);

        verify(notificationService).send(first);
        verify(notificationService).send(second);
        verify(notificationService).send(third);
    }
}

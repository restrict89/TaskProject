package org.example.infrastructure.messaging.notification;

import org.example.config.AsyncConfig;
import org.example.domain.Task;
import org.example.domain.User;
import org.example.repository.TaskRepository;
import org.example.repository.UserRepository;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@SpringJUnitConfig({AsyncConfig.class, AsyncNotificationDispatcher.class,
        AsyncNotificationDispatcherTest.TestConfig.class})
class AsyncNotificationDispatcherTest {
    @Configuration(proxyBeanMethods = false)
    static class TestConfig {
        @Bean
        TaskRepository taskRepository() { return mock(TaskRepository.class); }
        @Bean
        UserRepository userRepository() { return mock(UserRepository.class); }
        @Bean
        NotificationService notificationService() {
            return mock(NotificationService.class);
        }
    }

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private AsyncNotificationDispatcher dispatcher;

    @Autowired
    private NotificationService notificationService;

    @AfterEach
    void clearMdc() {
        MDC.clear();
    }

    @Test
    void shouldDispatchOnExecutorWithCallerMdcWithoutBlockingCaller() throws Exception {
        User user = new User("Async user", "async@example.com");
        Task task = user.createProject("Async project").addTask("Notify", "Async notification");
        when(taskRepository.findById(task.getId())).thenReturn(Optional.of(task));
        when(userRepository.findById(user.getId())).thenReturn(Optional.of(user));
        Thread caller = Thread.currentThread();
        CompletableFuture<Invocation> observed = new CompletableFuture<>();
        CountDownLatch release = new CountDownLatch(1);
        CountDownLatch finished = new CountDownLatch(1);
        doAnswer(invocation -> {
            try {
                observed.complete(new Invocation(Thread.currentThread(), MDC.get("requestId")));
                if (!release.await(5, TimeUnit.SECONDS)) {
                    throw new AssertionError("Caller did not release notification");
                }
            } finally {
                finished.countDown();
            }
            return null;
        }).when(notificationService).notifyTaskCompleted(task, user);

        MDC.put("requestId", "request-async-123");
        try {
            dispatcher.notifyTaskCompleted(task.getId(), user.getId());
            Invocation invocation = observed.get(5, TimeUnit.SECONDS);
            assertNotSame(caller, invocation.thread());
            assertTrue(invocation.thread().getName().startsWith("notification-"));
            assertEquals("request-async-123", invocation.requestId());
            assertEquals("request-async-123", MDC.get("requestId"));
            // The caller returned while the notification is still waiting for release.
            assertEquals(1, finished.getCount());
        } finally {
            release.countDown();
            assertTrue(finished.await(5, TimeUnit.SECONDS));
        }
        verify(notificationService, times(1)).notifyTaskCompleted(task, user);
    }

    private record Invocation(Thread thread, String requestId) {
    }
}

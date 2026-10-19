package org.example.notification;

import org.example.domain.User;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.Semaphore;

@Service
public class NotificationBatchService {
    private static final Logger log = LoggerFactory.getLogger(NotificationBatchService.class);

    public void sendNotifications(
            List<User> users,
            NotificationService notificationService
    ) throws InterruptedException {
        Objects.requireNonNull(users, "users");
        Objects.requireNonNull(notificationService, "notificationService");

        ExecutorService executor = Executors.newFixedThreadPool(10);
        Semaphore semaphore = new Semaphore(5);
        List<Future<?>> futures = new ArrayList<>(users.size());

        try {
            for (User user : users) {
                futures.add(executor.submit(() -> {
                    semaphore.acquire();
                    try {
                        notificationService.send(user);
                    } finally {
                        semaphore.release();
                    }
                    return null;
                }));
            }

            for (Future<?> future : futures) {
                try {
                    future.get();
                } catch (ExecutionException exception) {
                    log.warn("Notification failed", exception.getCause());
                }
            }
        } catch (InterruptedException exception) {
            for (Future<?> future : futures) {
                future.cancel(true);
            }
            executor.shutdownNow();
            Thread.currentThread().interrupt();
            throw exception;
        } finally {
            executor.shutdown();
        }
    }
}

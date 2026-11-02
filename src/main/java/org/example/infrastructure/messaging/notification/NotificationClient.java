package org.example.infrastructure.messaging.notification;

import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import org.example.infrastructure.messaging.notification.dto.TaskCompletedNotificationRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import io.github.resilience4j.retry.annotation.Retry;

import java.util.UUID;

@Component
public class NotificationClient {
    private final RestClient notificationRestClient;

    public NotificationClient(RestClient notificationRestClient) {
        this.notificationRestClient = notificationRestClient;
    }

    @CircuitBreaker(name = "notificationService")
    @Retry(name = "notificationService")
    public void sendTaskCompleted(UUID taskId, UUID userId) {
        notificationRestClient.post()
                .uri("/api/notifications/task-completed")
                .body(new TaskCompletedNotificationRequest(taskId, userId))
                .retrieve()
                .toBodilessEntity();
    }
}

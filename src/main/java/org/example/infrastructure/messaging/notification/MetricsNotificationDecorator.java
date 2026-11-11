package org.example.infrastructure.messaging.notification;

import lombok.extern.slf4j.Slf4j;

@Slf4j
public class MetricsNotificationDecorator implements NotificationSender{
    private final NotificationSender notificationSender;

    public MetricsNotificationDecorator(NotificationSender notificationSender) {
        this.notificationSender = notificationSender;
    }

    @Override
    public void send(String recipient, String message) {
        long startedAt = System.nanoTime();
        try {
            notificationSender.send(recipient, message);
        } finally {
            long durationNanos = System.nanoTime() - startedAt;
            log.info("Notification send duration: {} ms",
                    durationNanos / 1_000_000.0);
        }
    }
}

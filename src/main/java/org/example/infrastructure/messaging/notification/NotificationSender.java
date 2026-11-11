package org.example.infrastructure.messaging.notification;

public interface NotificationSender {
    void send(String recipient, String message);
}

package org.example.infrastructure.messaging.notification.adapter;

import lombok.RequiredArgsConstructor;
import org.example.infrastructure.messaging.externalclient.ExternalNotificationClient;
import org.example.infrastructure.messaging.notification.NotificationSender;

@RequiredArgsConstructor
public class ExternalNotificationAdapter implements NotificationSender {
    private final ExternalNotificationClient externalNotificationClient;

    @Override
    public void send(String recipient, String message) {
        externalNotificationClient.deliver(recipient, message);
    }
}

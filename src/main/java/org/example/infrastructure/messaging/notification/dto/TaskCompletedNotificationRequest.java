package org.example.infrastructure.messaging.notification.dto;

import java.util.UUID;

public record TaskCompletedNotificationRequest(
        UUID taskId,
        UUID userId
) {}

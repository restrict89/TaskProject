package org.example.infrastructure.messaging.notification.dto;

import java.util.UUID;

public record TaskEvent(UUID taskId,
                        String recipient
) {
}

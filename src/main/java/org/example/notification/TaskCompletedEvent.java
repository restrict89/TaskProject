package org.example.notification;

import java.util.UUID;

public record TaskCompletedEvent(
        UUID taskId,
        UUID assigneeId
) {
}

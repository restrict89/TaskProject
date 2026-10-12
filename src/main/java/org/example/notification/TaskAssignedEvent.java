package org.example.notification;

import java.util.UUID;

public record TaskAssignedEvent(
        UUID taskId,
        UUID assigneeId
) {
}

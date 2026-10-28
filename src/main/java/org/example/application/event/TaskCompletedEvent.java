package org.example.application.event;

import java.util.UUID;

public record TaskCompletedEvent(
        UUID eventId,
        UUID taskId,
        UUID assigneeId
) {
}

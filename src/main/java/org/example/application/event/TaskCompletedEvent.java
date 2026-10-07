package org.example.application.event;

import java.util.UUID;

public record TaskCompletedEvent(
        UUID taskId,
        UUID assigneeId
) {
}

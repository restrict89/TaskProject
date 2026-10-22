package org.example.event;

import java.util.UUID;

public record TaskCompletedEvent(
        UUID taskId,
        UUID assigneeId
) {
}

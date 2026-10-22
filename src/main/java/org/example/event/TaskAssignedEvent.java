package org.example.event;

import java.util.UUID;

public record TaskAssignedEvent(
        UUID taskId,
        UUID assigneeId
) {
}

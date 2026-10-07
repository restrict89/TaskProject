package org.example.application.event;

import java.util.UUID;

public record TaskAssignedEvent(
        UUID taskId,
        UUID assigneeId
) {
}

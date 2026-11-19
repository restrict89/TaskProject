package org.example.application.mediator;

import java.util.UUID;

public record CreateTaskCommand(
        UUID projectId,
        String title,
        String description
) implements Command<UUID> {
}

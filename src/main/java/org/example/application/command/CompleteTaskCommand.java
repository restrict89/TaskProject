package org.example.application.command;

import java.util.Objects;
import java.util.UUID;

public record CompleteTaskCommand(
        UUID commandId,
        UUID taskId
) implements TaskCommand {

    public CompleteTaskCommand {
        Objects.requireNonNull(commandId, "commandId cannot be null");
        Objects.requireNonNull(taskId, "taskId cannot be null");
    }
}

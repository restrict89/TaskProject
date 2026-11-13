package org.example.application.command;

import java.util.Objects;
import java.util.UUID;

public record AssignTaskCommand(
        UUID commandId,
        UUID taskId,
        UUID assigneeId) implements TaskCommand {
    public AssignTaskCommand {
        Objects.requireNonNull(commandId, "commandId cannot be null");
        Objects.requireNonNull(taskId, "taskId cannot be null");
        Objects.requireNonNull(assigneeId, "assigneeId cannot be null");
    }
}

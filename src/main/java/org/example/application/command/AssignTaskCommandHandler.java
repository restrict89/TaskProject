package org.example.application.command;

import org.example.application.TaskService;

import java.util.Objects;

public class AssignTaskCommandHandler implements CommandHandler<AssignTaskCommand> {
    private final TaskService taskService;

    public AssignTaskCommandHandler(TaskService taskService) {
        this.taskService = Objects.requireNonNull(taskService, "taskService");
    }

    @Override
    public void handle(AssignTaskCommand command) {
        Objects.requireNonNull(command, "command");
        taskService.assign(command.taskId(), command.assigneeId());
    }
}

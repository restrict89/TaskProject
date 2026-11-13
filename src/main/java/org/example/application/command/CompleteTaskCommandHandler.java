package org.example.application.command;

import org.example.application.TaskService;

import java.util.Objects;

public class CompleteTaskCommandHandler implements CommandHandler<CompleteTaskCommand> {
    private final TaskService taskService;

    public CompleteTaskCommandHandler(TaskService taskService) {
        this.taskService = Objects.requireNonNull(taskService, "taskService");
    }

    @Override
    public void handle(CompleteTaskCommand command) {
        Objects.requireNonNull(command, "command");
        taskService.complete(command.taskId());
    }
}

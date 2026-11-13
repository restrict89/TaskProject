package org.example.application.command;

import org.example.application.TaskService;
import org.springframework.stereotype.Component;

import java.util.Objects;

@Component
public class CompleteTaskCommandHandler implements CommandHandler<CompleteTaskCommand> {
    private final TaskService taskService;

    public CompleteTaskCommandHandler(TaskService taskService) {
        this.taskService = Objects.requireNonNull(taskService, "taskService");
    }

    @Override
    public Class<CompleteTaskCommand> commandType() {
        return CompleteTaskCommand.class;
    }

    @Override
    public void handle(CompleteTaskCommand command) {
        Objects.requireNonNull(command, "command");
        taskService.complete(command.taskId());
    }
}

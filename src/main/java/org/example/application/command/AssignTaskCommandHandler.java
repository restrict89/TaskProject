package org.example.application.command;

import org.example.application.TaskService;
import org.springframework.stereotype.Component;

import java.util.Objects;

@Component
public class AssignTaskCommandHandler implements CommandHandler<AssignTaskCommand> {
    private final TaskService taskService;

    public AssignTaskCommandHandler(TaskService taskService) {
        this.taskService = Objects.requireNonNull(taskService, "taskService");
    }

    @Override
    public Class<AssignTaskCommand> commandType() {
        return AssignTaskCommand.class;
    }

    @Override
    public void handle(AssignTaskCommand command) {
        Objects.requireNonNull(command, "command");
        taskService.assign(command.taskId(), command.assigneeId());
    }
}

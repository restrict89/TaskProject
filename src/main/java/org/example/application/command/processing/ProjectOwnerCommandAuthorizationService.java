package org.example.application.command.processing;

import org.example.application.command.AssignTaskCommand;
import org.example.application.command.CompleteTaskCommand;
import org.example.application.command.TaskCommand;
import org.example.repository.TaskRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;
import java.util.UUID;

@Service
public class ProjectOwnerCommandAuthorizationService implements CommandAuthorizationService {
    private final TaskRepository taskRepository;

    public ProjectOwnerCommandAuthorizationService(TaskRepository taskRepository) {
        this.taskRepository = Objects.requireNonNull(taskRepository, "taskRepository");
    }

    @Override
    @Transactional(readOnly = true)
    public void checkAccess(TaskCommand command) {
        Objects.requireNonNull(command, "command");
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken) {
            throw new AccessDeniedException("Access denied");
        }

        UUID taskId = switch (command) {
            case AssignTaskCommand assign -> assign.taskId();
            case CompleteTaskCommand complete -> complete.taskId();
            default -> throw new AccessDeniedException("Unsupported command type");
        };
        var task = taskRepository.findByIdWithProjectAndAssignee(taskId)
                .orElseThrow(() -> new AccessDeniedException("Access denied"));
        if (!task.getProject().getOwner().getEmail().equals(authentication.getName())) {
            throw new AccessDeniedException("Access denied");
        }
    }
}

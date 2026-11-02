package org.example.infrastructure.messaging.notification;

import org.example.application.event.TaskAssignedEvent;
import org.example.application.event.TaskCompletedEvent;

import org.example.domain.Task;
import org.example.domain.User;
import org.example.exception.TaskNotFoundException;
import org.example.exception.UserNotFoundException;
import org.example.repository.TaskRepository;
import org.example.repository.UserRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.Objects;

@Component
public class TaskNotificationListener {
    private final TaskRepository taskRepository;
    private final UserRepository userRepository;
    private final NotificationService notificationService;

    public TaskNotificationListener(
            TaskRepository taskRepository,
            UserRepository userRepository,
            NotificationService notificationService
    ) {
        this.taskRepository = Objects.requireNonNull(taskRepository, "taskRepository");
        this.userRepository = Objects.requireNonNull(userRepository, "userRepository");
        this.notificationService = Objects.requireNonNull(notificationService, "notificationService");
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Transactional(propagation = Propagation.REQUIRES_NEW, readOnly = true)
    public void onTaskAssigned(TaskAssignedEvent event) {
        Task task = taskRepository.findById(event.taskId())
                .orElseThrow(() -> new TaskNotFoundException(event.taskId()));

        User assignee = userRepository.findById(event.assigneeId())
                .orElseThrow(() -> new UserNotFoundException(event.assigneeId()));

        notificationService.notifyTaskAssigned(task, assignee);
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Transactional(propagation = Propagation.REQUIRES_NEW, readOnly = true)
    public void onTaskCompleted(TaskCompletedEvent event) {
        Task task = taskRepository.findById(event.taskId())
                .orElseThrow(() -> new TaskNotFoundException(event.taskId()));

        User assignee = userRepository.findById(event.assigneeId())
                .orElseThrow(() -> new UserNotFoundException(event.assigneeId()));

        notificationService.notifyTaskCompleted(task, assignee);
    }
}

package org.example.application;

import org.example.domain.Task;
import org.example.domain.User;
import org.example.notification.NotificationService;
import org.example.repository.TaskRepository;
import org.example.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;
import java.util.UUID;

@Service
public class TaskService {

    private final TaskRepository taskRepository;
    private final UserRepository userRepository;
    private final NotificationService notificationService;

    public TaskService(
            TaskRepository taskRepository,
            UserRepository userRepository,
            NotificationService notificationService
    ) {
        this.taskRepository = Objects.requireNonNull(
                taskRepository, "taskRepository"
        );
        this.userRepository = Objects.requireNonNull(
                userRepository, "userRepository"
        );
        this.notificationService = Objects.requireNonNull(
                notificationService, "notificationService"
        );
    }

    @Transactional
    public void assign(UUID taskId, UUID userId) {
        Objects.requireNonNull(taskId, "taskId");
        Objects.requireNonNull(userId, "userId");

        Task task = taskRepository.findById(taskId)
                .orElseThrow();

        User user = userRepository.findById(userId)
                .orElseThrow();

        task.assignTo(user);

        notificationService.notifyTaskAssigned(task, user);
    }

    @Transactional
    public void start(UUID taskId) {
        Objects.requireNonNull(taskId, "taskId");

        Task task = taskRepository.findById(taskId).orElseThrow();

        task.startProgress();
    }

    @Transactional
    public void complete(UUID taskId) {
        Objects.requireNonNull(taskId, "taskId");

        Task task = taskRepository.findById(taskId).orElseThrow();

        task.complete();
        if (task.getAssignee() != null) {
            notificationService.notifyTaskCompleted(task, task.getAssignee());
        }
    }
}

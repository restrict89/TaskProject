package org.example.infrastructure.messaging.notification;

import org.example.domain.Task;
import org.example.domain.User;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.example.repository.TaskRepository;
import org.example.repository.UserRepository;
import org.example.exception.TaskNotFoundException;
import org.example.exception.UserNotFoundException;
import java.util.UUID;

@Service
public class AsyncNotificationDispatcher {

    private final NotificationService notificationService;

    private final TaskRepository taskRepository;
    private final UserRepository userRepository;

    public AsyncNotificationDispatcher(
            NotificationService notificationService,
            TaskRepository taskRepository,
            UserRepository userRepository
    ) {
        this.notificationService = notificationService;
        this.taskRepository = taskRepository;
        this.userRepository = userRepository;
    }

    @Async("notificationExecutor")
    @Transactional(readOnly = true)
    public void notifyTaskCompleted(UUID taskId, UUID userId) {
        Task task = taskRepository.findById(taskId)
                .orElseThrow(() -> new TaskNotFoundException(taskId));
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new UserNotFoundException(userId));
        notificationService.notifyTaskCompleted(task, user);
    }
}

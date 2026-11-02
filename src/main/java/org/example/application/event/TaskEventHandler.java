package org.example.application.event;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.example.domain.Task;
import org.example.domain.User;
import org.example.exception.TaskNotFoundException;
import org.example.exception.UserNotFoundException;
import org.example.infrastructure.messaging.notification.NotificationService;
import org.example.repository.ProcessedEventRepository;
import org.example.repository.TaskRepository;
import org.example.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@Slf4j
@RequiredArgsConstructor
public class TaskEventHandler {

    private final ProcessedEventRepository processedEventRepository;
    private final TaskRepository taskRepository;
    private final UserRepository userRepository;
    private final NotificationService notificationService;

    @Transactional
    public void handle(TaskCompletedEvent event) {
        int result = processedEventRepository.insertIfAbsent(event.eventId());
        if (result == 0) {
            log.debug("Skipping duplicate event: eventId={}", event.eventId());
            return;
        }

        UUID taskId = event.taskId();
        Task task = taskRepository.findById(taskId)
                .orElseThrow(() -> new TaskNotFoundException(taskId));

        UUID assigneeId = event.assigneeId();
        if (assigneeId == null) {
            log.debug("Skipping notification: taskId={} has no assignee", event.taskId());
            return;
        }

        User assignee = userRepository.findById(assigneeId)
                .orElseThrow(() -> new UserNotFoundException(assigneeId));

        notificationService.notifyTaskCompleted(task, assignee);

        log.info("Event processed successfully: eventId={}, taskId={}, assigneeId={}",
                event.eventId(), event.taskId(), event.assigneeId());
    }
}
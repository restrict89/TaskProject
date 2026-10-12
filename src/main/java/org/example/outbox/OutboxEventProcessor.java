package org.example.outbox;

import org.example.domain.OutboxEvent;
import org.example.domain.Task;
import org.example.domain.User;
import org.example.exception.TaskNotFoundException;
import org.example.exception.UserNotFoundException;
import org.example.helper.JsonHelper;
import org.example.notification.NotificationService;
import org.example.notification.TaskAssignedEvent;
import org.example.notification.TaskCompletedEvent;
import org.example.repository.OutboxEventRepository;
import org.example.repository.TaskRepository;
import org.example.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;
import java.util.UUID;

@Service
public class OutboxEventProcessor {
    private final OutboxEventRepository outboxEventRepository;
    private final TaskRepository taskRepository;
    private final UserRepository userRepository;
    private final NotificationService notificationService;
    private final JsonHelper jsonHelper;

    public OutboxEventProcessor(
            OutboxEventRepository outboxEventRepository,
            TaskRepository taskRepository,
            UserRepository userRepository,
            NotificationService notificationService,
            JsonHelper jsonHelper
    ) {
        this.outboxEventRepository = Objects.requireNonNull(
                outboxEventRepository, "outboxEventRepository"
        );
        this.taskRepository = Objects.requireNonNull(
                taskRepository, "taskRepository"
        );
        this.userRepository = Objects.requireNonNull(
                userRepository, "userRepository"
        );
        this.notificationService = Objects.requireNonNull(
                notificationService, "notificationService"
        );
        this.jsonHelper = Objects.requireNonNull(jsonHelper, "jsonHelper");
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void process(UUID eventId) {
        OutboxEvent event = outboxEventRepository.findById(eventId)
                .orElseThrow();

        if (event.getProcessedAt() != null) {
            return;
        }

        OutboxEventType eventType = OutboxEventType.valueOf(event.getEventType());

        switch (eventType) {
            case TASK_ASSIGNED -> processTaskAssigned(event);
            case TASK_COMPLETED -> processTaskCompleted(event);
        }
    }

    private void processTaskAssigned(OutboxEvent event) {
        TaskAssignedEvent payload = jsonHelper.fromJson(
                event.getPayload(),
                TaskAssignedEvent.class
        );

        Task task = taskRepository.findById(payload.taskId())
                .orElseThrow(() -> new TaskNotFoundException(payload.taskId()));

        User assignee = userRepository.findById(payload.assigneeId())
                .orElseThrow(() -> new UserNotFoundException(payload.assigneeId()));

        notificationService.notifyTaskAssigned(task, assignee);
        event.markProcessed();
    }

    private void processTaskCompleted(OutboxEvent event) {
        TaskCompletedEvent payload = jsonHelper.fromJson(
                event.getPayload(),
                TaskCompletedEvent.class
        );

        Task task = taskRepository.findById(payload.taskId())
                .orElseThrow(() -> new TaskNotFoundException(payload.taskId()));

        User assignee = userRepository.findById(payload.assigneeId())
                .orElseThrow(() -> new UserNotFoundException(payload.assigneeId()));

        notificationService.notifyTaskCompleted(task, assignee);
        event.markProcessed();
    }
}

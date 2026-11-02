package org.example.infrastructure.messaging.outbox;

import lombok.RequiredArgsConstructor;
import org.example.domain.OutboxEvent;
import org.example.domain.Task;
import org.example.domain.User;
import org.example.exception.TaskNotFoundException;
import org.example.exception.UserNotFoundException;
import org.example.helper.JsonHelper;
import org.example.infrastructure.messaging.kafka.producer.TaskEventProducer;
import org.example.infrastructure.messaging.notification.NotificationService;
import org.example.application.event.TaskAssignedEvent;
import org.example.application.event.TaskCompletedEvent;
import org.example.repository.OutboxEventRepository;
import org.example.repository.TaskRepository;
import org.example.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
public class OutboxEventProcessor {
    private final OutboxEventRepository outboxEventRepository;
    private final TaskRepository taskRepository;
    private final UserRepository userRepository;
    private final NotificationService notificationService;
    private final JsonHelper jsonHelper;
    private final TaskEventProducer taskEventProducer;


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

        taskEventProducer.publishAndWait(payload);
        event.markProcessed();
    }
}

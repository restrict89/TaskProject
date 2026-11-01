package org.example.application;

import lombok.RequiredArgsConstructor;
import org.example.annotation.AuditAction;
import org.example.domain.*;
import org.example.exception.ProjectNotFoundException;
import org.example.helper.JsonHelper;
import org.example.dto.response.TaskResponse;
import org.example.exception.TaskNotFoundException;
import org.example.exception.UserNotFoundException;
import org.example.mapper.TaskMapper;
import org.example.application.event.TaskAssignedEvent;
import org.example.application.event.TaskCompletedEvent;
import org.example.repository.*;
import org.example.specification.TaskSpecifications;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;
import java.util.UUID;

import static org.example.infrastructure.messaging.outbox.OutboxEventType.TASK_ASSIGNED;
import static org.example.infrastructure.messaging.outbox.OutboxEventType.TASK_COMPLETED;

@Service
@RequiredArgsConstructor
public class TaskService {

    private final TaskRepository taskRepository;
    private final UserRepository userRepository;
    private final OutboxEventRepository outboxEventRepository;
    private final ProjectRepository projectRepository;
    private final IdempotencyRecordRepository idempotencyRecordRepository;
    private final JsonHelper jsonHelper;
    private final TaskMapper taskMapper;

    @Transactional(readOnly = true)
    public Page<Task> searchTasks(TaskStatus status, UUID assigneeId, Pageable pageable) {
        Specification<Task> specification = TaskSpecifications.hasStatus(status)
                .and(TaskSpecifications.hasAssignee(assigneeId));

        return taskRepository.findAll(specification, pageable);
    }

    @Transactional(readOnly = true)
    public TaskResponse getTask(UUID taskId) {
        Objects.requireNonNull(taskId, "taskId");

        Task task = taskRepository.findByIdWithProjectAndAssignee(taskId)
                .orElseThrow(() -> new TaskNotFoundException(taskId));

        return taskMapper.toResponse(task);
    }

    @Transactional
    public void assign(UUID taskId, UUID userId) {
        Objects.requireNonNull(taskId, "taskId");
        Objects.requireNonNull(userId, "userId");

        Task task = taskRepository.findById(taskId)
                .orElseThrow(() -> new TaskNotFoundException(taskId));

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new UserNotFoundException(userId));

        task.assignTo(user);

        String payload = jsonHelper.toJson(new TaskAssignedEvent(task.getId(), user.getId(), java.time.Instant.now()));

        outboxEventRepository.save(new OutboxEvent(TASK_ASSIGNED.name(), payload));
    }

    @Transactional
    @AuditAction(action = "TASK_STARTED")
    public void start(UUID taskId) {
        Objects.requireNonNull(taskId, "taskId");

        Task task = taskRepository.findById(taskId)
                .orElseThrow(() -> new TaskNotFoundException(taskId));

        task.startProgress();
    }

    @Transactional
    @AuditAction(
            action = "TASK_COMPLETED",
            includeArguments = true
    )
    public void complete(UUID taskId) {
        Objects.requireNonNull(taskId, "taskId");

        Task task = taskRepository.findById(taskId)
                .orElseThrow(() -> new TaskNotFoundException(taskId));

        if (task.getStatus() == TaskStatus.DONE) {
            return;
        }

        task.complete();

        User assignee = task.getAssignee();
        if (assignee != null) {
            UUID eventId = UUID.randomUUID();
            String payload = jsonHelper.toJson(new TaskCompletedEvent(eventId, task.getId(), assignee.getId()));
            outboxEventRepository.save(new OutboxEvent(eventId, TASK_COMPLETED.name(), payload));
        }
    }

    @Transactional
    public void completeTask(UUID taskId) {
        Task task = taskRepository.findByIdForUpdate(taskId)
                .orElseThrow();

        task.complete();
    }

    @Transactional
    public Task createTask(
            String idempotencyKey,
            String requestHash,
            UUID projectId,
            String title,
            String description
    ) {
        int inserted = idempotencyRecordRepository
                .insertIfAbsent(idempotencyKey, requestHash);

        if (inserted == 0) {
            IdempotencyRecord record = idempotencyRecordRepository.findById(idempotencyKey)
                    .orElseThrow(() -> new IllegalStateException("Idempotency record not found"));

            if (!Objects.equals(record.getRequestHash(), requestHash)) {
                throw new IllegalStateException("Request hash mismatch");
            }

            if (record.getTask() == null) {
                throw new IllegalStateException("Task is not attached");
            }

            return record.getTask();
        }
        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new ProjectNotFoundException(projectId));

        Task task = project.addTask(title, description);

        IdempotencyRecord updatableRecord = idempotencyRecordRepository.findById(idempotencyKey)
                .orElseThrow(() -> new IllegalStateException("Idempotency record not found"));

        updatableRecord.attachTask(task);

        return task;
    }
}

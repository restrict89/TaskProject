package org.example.application;

import org.example.annotation.AuditAction;
import org.example.domain.TaskStatus;
import org.example.helper.JsonHelper;
import org.example.domain.OutboxEvent;
import org.example.domain.Task;
import org.example.domain.User;
import org.example.dto.response.TaskResponse;
import org.example.exception.TaskNotFoundException;
import org.example.exception.UserNotFoundException;
import org.example.mapper.TaskMapper;
import org.example.event.TaskAssignedEvent;
import org.example.notification.AsyncNotificationDispatcher;
import org.example.repository.OutboxEventRepository;
import org.example.repository.TaskRepository;
import org.example.repository.UserRepository;
import org.example.specification.TaskSpecifications;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.Objects;
import java.util.UUID;

import static org.example.outbox.OutboxEventType.TASK_ASSIGNED;

@Service
public class TaskService {

    private final TaskRepository taskRepository;
    private final UserRepository userRepository;
    private final OutboxEventRepository outboxEventRepository;
    private final JsonHelper jsonHelper;
    private final TaskMapper taskMapper;
    private final AsyncNotificationDispatcher notificationDispatcher;

    public TaskService(
            TaskRepository taskRepository,
            UserRepository userRepository,
            OutboxEventRepository outboxEventRepository,
            JsonHelper jsonHelper,
            TaskMapper taskMapper,
            AsyncNotificationDispatcher notificationDispatcher
    ) {
        this.taskRepository = Objects.requireNonNull(
                taskRepository, "taskRepository"
        );
        this.userRepository = Objects.requireNonNull(
                userRepository, "userRepository"
        );
        this.outboxEventRepository = Objects.requireNonNull(
                outboxEventRepository, "outboxEventRepository"
        );
        this.jsonHelper = Objects.requireNonNull(
                jsonHelper, "jsonHelper"
        );
        this.taskMapper = Objects.requireNonNull(
                taskMapper, "taskMapper"
        );
        this.notificationDispatcher = Objects.requireNonNull(notificationDispatcher, "notificationDispatcher");
    }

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

        String payload = jsonHelper.toJson(new TaskAssignedEvent(task.getId(), user.getId()));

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
            UUID assigneeId = assignee.getId();
            if (TransactionSynchronizationManager.isActualTransactionActive()) {
                TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                    @Override
                    public void afterCommit() {
                        notificationDispatcher.notifyTaskCompleted(taskId, assigneeId);
                    }
                });
            } else {
                notificationDispatcher.notifyTaskCompleted(taskId, assigneeId);
            }
        }
    }

    @Transactional
    public void completeTask(UUID taskId) {
        Task task = taskRepository.findByIdForUpdate(taskId)
                .orElseThrow();

        task.complete();
    }
}

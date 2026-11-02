package org.example.application;

import static org.example.testsupport.UserTestSupport.testUser;
import jakarta.persistence.EntityManager;
import org.example.domain.OutboxEvent;
import org.example.domain.Project;
import org.example.domain.Task;
import org.example.domain.TaskStatus;
import org.example.domain.User;
import org.example.exception.InvalidTaskStateException;
import org.example.exception.TaskNotFoundException;
import org.example.helper.JsonHelper;
import org.example.infrastructure.messaging.notification.NotificationService;
import org.example.application.event.TaskCompletedEvent;
import org.example.repository.OutboxEventRepository;
import org.example.repository.ProjectRepository;
import org.example.repository.TaskRepository;
import org.example.repository.UserRepository;
import org.hibernate.Session;
import org.junit.jupiter.api.Test;
import org.example.testsupport.TestRsaKeyConfig;
import org.springframework.context.annotation.Import;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.example.testsupport.JpaTestSupport.flushAndClear;
import static org.example.testsupport.JsonTestHelper.readPayload;
import static org.example.infrastructure.messaging.outbox.OutboxEventType.TASK_COMPLETED;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;

@SpringBootTest(properties = "outbox.scheduler.enabled=false")
@Import(TestRsaKeyConfig.class)
@Testcontainers
public class TaskServiceIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres =
            new PostgreSQLContainer<>("postgres:17-alpine");

    @Autowired
    private ProjectService projectService;

    @Autowired
    private TaskService taskService;

    @Autowired
    private org.example.infrastructure.messaging.outbox.OutboxEventProcessor outboxEventProcessor;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private OutboxEventRepository outboxEventRepository;

    @Autowired
    private JsonHelper jsonHelper;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @MockitoBean
    private NotificationService notificationService;

    @MockitoBean
    private org.springframework.kafka.core.KafkaTemplate<String, TaskCompletedEvent> kafkaTemplate;


    @Test
    @Transactional
    void shouldSearchTasksByStatusAndAssigneeWithPagination() {
        User assignee = userRepository.save(testUser("Search Assignee", "search-assignee@example.com"));
        User otherAssignee = userRepository.save(testUser("Other Assignee", "search-other@example.com"));
        Project project = assignee.createProject("Search tasks");

        Task first = project.addTask("Alpha", "First matching task");
        first.assignTo(assignee);
        first.startProgress();
        Task second = project.addTask("Beta", "Second matching task");
        second.assignTo(assignee);
        second.startProgress();

        Task wrongStatus = project.addTask("A different status", "Must be excluded");
        wrongStatus.assignTo(assignee);
        Task wrongAssignee = project.addTask("A different assignee", "Must be excluded");
        wrongAssignee.assignTo(otherAssignee);
        wrongAssignee.startProgress();
        Task unassigned = project.addTask("An unassigned task", "Must be excluded");
        unassigned.startProgress();
        projectRepository.save(project);
        flushAndClear(entityManager);

        PageRequest pageable = PageRequest.of(1, 1, Sort.by("title"));
        Page<Task> result = taskService.searchTasks(TaskStatus.IN_PROGRESS, assignee.getId(), pageable);

        assertEquals(2, result.getTotalElements());
        assertEquals(2, result.getTotalPages());
        assertEquals(1, result.getNumber());
        assertEquals(1, result.getSize());
        assertEquals(List.of(second.getId()), result.getContent().stream().map(Task::getId).toList());
        Task found = result.getContent().getFirst();
        assertEquals(TaskStatus.IN_PROGRESS, found.getStatus());
        assertEquals(assignee.getId(), found.getAssignee().getId());
    }

    @Test
    @Transactional
    void shouldStartTaskUsingDirtyChecking() {
        User owner = testUser("Anna", "anna@example.com");
        userRepository.save(owner);

        Project project = owner.createProject("Backend");
        projectRepository.save(project);

        UUID projectId = project.getId();
        UUID taskId = projectService.addTask(projectId, "Implement login", "Add authentication");

        flushAndClear(entityManager);

        taskService.start(taskId);

        flushAndClear(entityManager);

        Task foundTask = taskRepository.findById(taskId)
                .orElseThrow();

        assertEquals(TaskStatus.IN_PROGRESS, foundTask.getStatus());
    }

    @Test
    @Transactional
    void shouldCompleteTaskUsingDirtyChecking() {
        User owner = testUser("Anna", "anna@example.com");
        userRepository.save(owner);

        Project project = owner.createProject("Backend");
        projectRepository.save(project);

        UUID projectId = project.getId();
        UUID taskId = projectService.addTask(projectId, "Implement login", "Add authentication");

        flushAndClear(entityManager);

        taskService.start(taskId);

        flushAndClear(entityManager);

        taskService.complete(taskId);

        flushAndClear(entityManager);

        Task foundTask = taskRepository.findById(taskId)
                .orElseThrow();

        assertEquals(TaskStatus.DONE, foundTask.getStatus());
    }

    @Test
    @Transactional
    void shouldSaveOutboxEventWhenTaskAssigned() {
        User owner = testUser("Anna", "anna@example.com");
        userRepository.save(owner);

        User assignee = testUser("Kate", "kate@example.com");
        userRepository.save(assignee);

        Project project = owner.createProject("Backend");
        projectRepository.save(project);

        UUID taskId = projectService.addTask(
                project.getId(),
                "Implement login",
                "Add authentication"
        );

        flushAndClear(entityManager);

        taskService.assign(taskId, assignee.getId());

        flushAndClear(entityManager);

        List<OutboxEvent> events = outboxEventRepository.findTaskAssignedEvents(taskId.toString());

        assertEquals(1, events.size());

        OutboxEvent event = events.getFirst();
        TaskAssignedPayload payload = readPayload(event.getPayload(), TaskAssignedPayload.class);

        assertEquals("TASK_ASSIGNED", event.getEventType());
        assertEquals(taskId.toString(), payload.taskId());
        assertEquals(assignee.getId().toString(), payload.assigneeId());
        assertNotNull(event.getId());
        assertNotNull(event.getCreatedAt());
        assertNull(event.getProcessedAt());
    }

    @Test
    void shouldSaveTaskAssignmentAndOutboxEventInSameTransaction() {
        AssignmentIds ids = transactionTemplate.execute(status -> {
            User owner = testUser("Outbox Owner", "outbox-owner@example.com");
            userRepository.save(owner);

            User assignee = testUser("Outbox Assignee", "outbox-assignee@example.com");
            userRepository.save(assignee);

            Project project = owner.createProject("Backend");
            projectRepository.save(project);

            UUID taskId = projectService.addTask(
                    project.getId(),
                    "Implement login",
                    "Add authentication"
            );

            return new AssignmentIds(taskId, assignee.getId());
        });

        transactionTemplate.executeWithoutResult(status ->
                taskService.assign(ids.taskId(), ids.assigneeId())
        );

        transactionTemplate.executeWithoutResult(status -> {
            Task foundTask = taskRepository.findById(ids.taskId())
                    .orElseThrow();

            List<OutboxEvent> events =
                    outboxEventRepository.findTaskAssignedEvents(ids.taskId().toString());

            assertEquals(1, events.size());

            OutboxEvent event = events.getFirst();
            TaskAssignedPayload payload = readPayload(event.getPayload(), TaskAssignedPayload.class);

            assertEquals(ids.assigneeId(), foundTask.getAssignee().getId());
            assertEquals("TASK_ASSIGNED", event.getEventType());
            assertEquals(ids.taskId().toString(), payload.taskId());
            assertEquals(ids.assigneeId().toString(), payload.assigneeId());
            assertNotNull(event.getId());
            assertNotNull(event.getCreatedAt());
            assertNull(event.getProcessedAt());
        });
    }

    @Test
    @Transactional
    void shouldSaveOutboxEventWhenTaskCompleted() {
        User owner = testUser("Anna", "anna@example.com");
        userRepository.save(owner);

        User assignee = testUser("Kate", "kate@example.com");
        userRepository.save(assignee);

        Project project = owner.createProject("Backend");
        projectRepository.save(project);

        UUID taskId = projectService.addTask(
                project.getId(),
                "Implement login",
                "Add authentication"
        );

        flushAndClear(entityManager);

        taskService.assign(taskId, assignee.getId());
        taskService.start(taskId);

        taskService.complete(taskId);

        flushAndClear(entityManager);

        List<OutboxEvent> events = outboxEventRepository.findByProcessedAtIsNullOrderByCreatedAtAscIdAsc()
                .stream()
                .filter(event -> event.getEventType().equals("TASK_COMPLETED"))
                .filter(event -> event.getPayload().contains(taskId.toString()))
                .toList();

        assertEquals(1, events.size());
        TaskCompletedEvent payload = jsonHelper.fromJson(events.getFirst().getPayload(), TaskCompletedEvent.class);
        assertEquals(events.getFirst().getId(), payload.eventId());
        assertEquals(taskId, payload.taskId());
        assertEquals(assignee.getId(), payload.assigneeId());
        assertNull(events.getFirst().getProcessedAt());
    }

    @Test
    @Transactional
    void shouldCompleteUnassignedTaskWithoutSavingCompletedOutboxEvent() {
        User owner = testUser("Anna", "anna@example.com");
        userRepository.save(owner);

        Project project = owner.createProject("Backend");
        projectRepository.save(project);

        UUID taskId = projectService.addTask(
                project.getId(),
                "Implement login",
                "Add authentication"
        );

        flushAndClear(entityManager);

        taskService.start(taskId);
        taskService.complete(taskId);

        flushAndClear(entityManager);

        Task foundTask = taskRepository.findById(taskId)
                .orElseThrow();

        assertEquals(TaskStatus.DONE, foundTask.getStatus());

        List<OutboxEvent> events = outboxEventRepository.findByProcessedAtIsNullOrderByCreatedAtAscIdAsc()
                .stream()
                .filter(event -> event.getEventType().equals("TASK_COMPLETED"))
                .filter(event -> event.getPayload().contains(taskId.toString()))
                .toList();

        assertEquals(0, events.size());
    }

    @Test
    void shouldPublishCompletionThroughOutboxAndRetryAfterKafkaFailure() {
        CompletedTaskIds ids = transactionTemplate.execute(status -> {
            User owner = testUser("Complete Owner", "complete-owner@example.com");
            userRepository.save(owner);

            User assignee = testUser("Complete Assignee", "complete-assignee@example.com");
            userRepository.save(assignee);

            Project project = owner.createProject("Backend");
            Task task = project.addTask("Implement login", "Add authentication");
            task.assignTo(assignee);
            task.startProgress();
            projectRepository.save(project);

            return new CompletedTaskIds(task.getId(), assignee.getId());
        });

        taskService.complete(ids.taskId());
        verify(notificationService, never()).notifyTaskCompleted(any(Task.class), any(User.class));
        List<OutboxEvent> events = outboxEventRepository.findTaskCompletedEvents(ids.taskId().toString());
        assertEquals(1, events.size());
        assertNull(events.getFirst().getProcessedAt());

        taskService.complete(ids.taskId());
        assertEquals(1, outboxEventRepository.findTaskCompletedEvents(ids.taskId().toString()).size());
        String taskKey = ids.taskId().toString();
        TaskCompletedEvent payload = new TaskCompletedEvent(events.getFirst().getId(), ids.taskId(), ids.assigneeId());
        org.mockito.Mockito.when(kafkaTemplate.send("task-events", taskKey, payload))
                .thenReturn(java.util.concurrent.CompletableFuture.failedFuture(
                        new RuntimeException("Kafka unavailable")));
        assertThrows(IllegalStateException.class,
                () -> outboxEventProcessor.process(events.getFirst().getId()));
        assertNull(outboxEventRepository.findById(events.getFirst().getId()).orElseThrow().getProcessedAt());

        var metadata = new org.apache.kafka.clients.producer.RecordMetadata(
                new org.apache.kafka.common.TopicPartition("task-events", 0), 0L, 0, 0L, 0, 0);
        var result = new org.springframework.kafka.support.SendResult<>(
                new org.apache.kafka.clients.producer.ProducerRecord<>("task-events", taskKey, payload), metadata);
        org.mockito.Mockito.when(kafkaTemplate.send("task-events", taskKey, payload))
                .thenReturn(java.util.concurrent.CompletableFuture.completedFuture(result));
        outboxEventProcessor.process(events.getFirst().getId());
        outboxEventProcessor.process(events.getFirst().getId());
        verify(kafkaTemplate, times(2)).send("task-events", taskKey, payload);
        verify(notificationService, never()).notifyTaskCompleted(any(Task.class), any(User.class));
        assertNotNull(outboxEventRepository.findById(events.getFirst().getId()).orElseThrow().getProcessedAt());
    }

    @Test
    @Transactional
    void shouldNotCompleteTodoTask() {
        User owner = testUser("Anna", "anna@example.com");
        userRepository.save(owner);

        Project project = owner.createProject("Backend");
        projectRepository.save(project);

        UUID taskId = projectService.addTask(
                project.getId(),
                "Implement login",
                "Add authentication"
        );

        flushAndClear(entityManager);

        assertThrows(
                InvalidTaskStateException.class,
                () -> taskService.complete(taskId)
        );

        flushAndClear(entityManager);

        Task foundTask = taskRepository.findById(taskId)
                .orElseThrow();

        assertEquals(TaskStatus.TODO, foundTask.getStatus());
    }

    @Test
    void shouldThrowWhenCompletingMissingTask() {
        UUID taskId = UUID.randomUUID();

        assertThrows(TaskNotFoundException.class, () -> taskService.complete(taskId));
    }

    @Test
    void shouldRejectConcurrentTaskCompletionWithOptimisticLocking() throws Exception {
        CompletedTaskIds ids = transactionTemplate.execute(status -> {
            User owner = testUser("Concurrent Owner", "concurrent-owner@example.com");
            userRepository.save(owner);

            User assignee = testUser("Concurrent Assignee", "concurrent-assignee@example.com");
            userRepository.save(assignee);

            Project project = owner.createProject("Backend");
            Task task = project.addTask("Complete concurrently", "Check optimistic locking");
            task.assignTo(assignee);
            task.startProgress();
            projectRepository.save(project);

            return new CompletedTaskIds(task.getId(), assignee.getId());
        });

        CountDownLatch bothLoaded = new CountDownLatch(2);
        CountDownLatch release = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);

        Callable<Void> completeTask = () -> {
            transactionTemplate.executeWithoutResult(status -> {
                Task task = taskRepository.findById(ids.taskId()).orElseThrow();
                assertEquals(TaskStatus.IN_PROGRESS, task.getStatus());
                bothLoaded.countDown();
                await(release);

                task.complete();
                outboxEventRepository.save(new OutboxEvent(
                        TASK_COMPLETED.name(),
                        jsonHelper.toJson(new TaskCompletedEvent(UUID.randomUUID(), task.getId(), ids.assigneeId()))
                ));
                taskRepository.flush();
            });
            return null;
        };

        Future<Void> first = executor.submit(completeTask);
        Future<Void> second = executor.submit(completeTask);

        try {
            assertTrue(bothLoaded.await(30, TimeUnit.SECONDS), "Both transactions must load the task");
            release.countDown();

            int successes = 0;
            List<Throwable> failures = new ArrayList<>();
            for (Future<Void> result : List.of(first, second)) {
                try {
                    result.get(30, TimeUnit.SECONDS);
                    successes++;
                } catch (ExecutionException exception) {
                    failures.add(exception.getCause());
                }
            }

            assertEquals(1, successes);
            assertEquals(1, failures.size());
            assertInstanceOf(OptimisticLockingFailureException.class, failures.getFirst());
        } finally {
            release.countDown();
            executor.shutdownNow();
            assertTrue(executor.awaitTermination(30, TimeUnit.SECONDS));
        }

        transactionTemplate.executeWithoutResult(status -> {
            Task task = taskRepository.findById(ids.taskId()).orElseThrow();

            assertEquals(TaskStatus.DONE, task.getStatus());
            assertEquals(1, outboxEventRepository.findTaskCompletedEvents(ids.taskId().toString()).size());
        });
    }

    @Test
    void shouldFailCompleteTaskWithLockNotAvailableWhenTaskIsLocked() throws Exception {
        // Commit the fixture before either competing transaction starts.
        UUID taskId = transactionTemplate.execute(status -> {
            User owner = testUser("Lock Owner", "lock-owner-" + UUID.randomUUID() + "@example.com");
            userRepository.save(owner);

            Project project = owner.createProject("Lock conflict");
            Task task = project.addTask("Complete locked task", "Check PostgreSQL lock timeout");
            task.startProgress();
            projectRepository.save(project);
            return task.getId();
        });

        CountDownLatch lockAcquired = new CountDownLatch(1);
        CountDownLatch releaseLock = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);

        Future<?> first = executor.submit(() -> transactionTemplate.executeWithoutResult(status -> {
            taskRepository.findByIdForUpdate(taskId).orElseThrow();
            lockAcquired.countDown();
            await(releaseLock);
        }));

        try {
            assertTrue(lockAcquired.await(10, TimeUnit.SECONDS), "T1 must acquire the task lock");

            Future<?> second = executor.submit(() -> transactionTemplate.executeWithoutResult(status -> {
                entityManager.unwrap(Session.class).doWork(connection -> {
                    try (Statement statement = connection.createStatement()) {
                        statement.execute("SET LOCAL lock_timeout = '500ms'");
                    }
                });
                taskService.completeTask(taskId);
            }));

            // The deadline is only a safety guard; success requires a PostgreSQL error.
            ExecutionException failure = assertThrows(
                    ExecutionException.class,
                    () -> second.get(10, TimeUnit.SECONDS)
            );
            SQLException sqlException = findSqlException(failure);
            assertEquals("55P03", sqlException.getSQLState(), "Expected PostgreSQL lock_not_available");
        } finally {
            releaseLock.countDown();
            try {
                first.get(10, TimeUnit.SECONDS);
            } finally {
                executor.shutdownNow();
                assertTrue(executor.awaitTermination(10, TimeUnit.SECONDS), "Transactions must finish");
            }
        }

        transactionTemplate.executeWithoutResult(status -> assertEquals(
                TaskStatus.IN_PROGRESS,
                taskRepository.findById(taskId).orElseThrow().getStatus()
        ));
    }

    private static SQLException findSqlException(Throwable failure) {
        Set<Throwable> visited = Collections.newSetFromMap(new IdentityHashMap<>());
        for (Throwable cause = failure; cause != null && visited.add(cause); cause = cause.getCause()) {
            if (cause instanceof SQLException sqlException) {
                return sqlException;
            }
        }
        throw new AssertionError("Expected SQLException in the cause chain", failure);
    }

    private static void await(CountDownLatch latch) {
        try {
            if (!latch.await(30, TimeUnit.SECONDS)) {
                throw new IllegalStateException("Timed out waiting for concurrent transaction");
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while waiting for concurrent transaction", exception);
        }
    }

    @Test
    void shouldKeepAssignmentWhenNotificationFailsAfterCommit() {
        AssignmentIds ids = transactionTemplate.execute(status -> {
            User owner = testUser("Keep Assignment Owner", "keep-assignment-owner@example.com");
            userRepository.save(owner);

            User assignee = testUser("Keep Assignment Assignee", "keep-assignment-assignee@example.com");
            userRepository.save(assignee);

            Project project = owner.createProject("Backend");
            projectRepository.save(project);

            UUID taskId = projectService.addTask(
                    project.getId(),
                    "Implement login",
                    "Add authentication"
            );

            return new AssignmentIds(taskId, assignee.getId());
        });

        doThrow(new RuntimeException("Notification failed"))
                .when(notificationService)
                .notifyTaskAssigned(any(Task.class), any(User.class));

        transactionTemplate.executeWithoutResult(status ->
                taskService.assign(ids.taskId(), ids.assigneeId())
        );

        Task foundTask = transactionTemplate.execute(status -> taskRepository.findById(ids.taskId())
                .orElseThrow());

        assertEquals(ids.assigneeId(), foundTask.getAssignee().getId());
    }

    @Test
    void shouldNotNotifyWhenAssignmentTransactionRollsBack() {
        AssignmentIds ids = transactionTemplate.execute(status -> {
            User owner = testUser("Rollback Transaction Owner", "rollback-transaction-owner@example.com");
            userRepository.save(owner);

            User assignee = testUser("Rollback Transaction Assignee", "rollback-transaction-assignee@example.com");
            userRepository.save(assignee);

            Project project = owner.createProject("Backend");
            projectRepository.save(project);

            UUID taskId = projectService.addTask(
                    project.getId(),
                    "Implement login",
                    "Add authentication"
            );

            return new AssignmentIds(taskId, assignee.getId());
        });

        reset(notificationService);

        transactionTemplate.executeWithoutResult(status -> {
            taskService.assign(ids.taskId(), ids.assigneeId());
            status.setRollbackOnly();
        });

        verify(notificationService, never())
                .notifyTaskAssigned(any(Task.class), any(User.class));

        Task foundTask = transactionTemplate.execute(status -> taskRepository.findById(ids.taskId())
                .orElseThrow());

        assertNull(foundTask.getAssignee());
    }

    private record AssignmentIds(UUID taskId, UUID assigneeId) {
    }

    private record TaskAssignedPayload(String taskId, String assigneeId, java.time.Instant occurredAt) {
    }

    private record TaskCompletedPayload(String eventId, String taskId, String assigneeId) {
    }

    private record CompletedTaskIds(UUID taskId, UUID assigneeId) {
    }
}

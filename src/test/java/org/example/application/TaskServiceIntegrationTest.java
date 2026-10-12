package org.example.application;

import jakarta.persistence.EntityManager;
import org.example.domain.OutboxEvent;
import org.example.domain.Project;
import org.example.domain.Task;
import org.example.domain.TaskStatus;
import org.example.domain.User;
import org.example.notification.NotificationService;
import org.example.repository.OutboxEventRepository;
import org.example.repository.ProjectRepository;
import org.example.repository.TaskRepository;
import org.example.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.List;
import java.util.UUID;

import static org.example.testsupport.JpaTestSupport.flushAndClear;
import static org.example.testsupport.JsonTestHelper.readPayload;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;

@SpringBootTest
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
    private UserRepository userRepository;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private OutboxEventRepository outboxEventRepository;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @MockitoBean
    private NotificationService notificationService;

    @Test
    @Transactional
    void shouldStartTaskUsingDirtyChecking() {
        User owner = new User("Anna", "anna@example.com");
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
        User owner = new User("Anna", "anna@example.com");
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
        User owner = new User("Anna", "anna@example.com");
        userRepository.save(owner);

        User assignee = new User("Kate", "kate@example.com");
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
            User owner = new User("Outbox Owner", "outbox-owner@example.com");
            userRepository.save(owner);

            User assignee = new User("Outbox Assignee", "outbox-assignee@example.com");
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
        User owner = new User("Anna", "anna@example.com");
        userRepository.save(owner);

        User assignee = new User("Kate", "kate@example.com");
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

        OutboxEvent event = events.getFirst();
        TaskCompletedPayload payload = readPayload(event.getPayload(), TaskCompletedPayload.class);

        assertEquals("TASK_COMPLETED", event.getEventType());
        assertEquals(taskId.toString(), payload.taskId());
        assertEquals(assignee.getId().toString(), payload.assigneeId());
        assertNotNull(event.getId());
        assertNotNull(event.getCreatedAt());
        assertNull(event.getProcessedAt());
    }

    @Test
    @Transactional
    void shouldCompleteUnassignedTaskWithoutSavingCompletedOutboxEvent() {
        User owner = new User("Anna", "anna@example.com");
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
    void shouldNotNotifyAssigneeDirectlyWhenTaskCompleted() {
        CompletedTaskIds ids = transactionTemplate.execute(status -> {
            User owner = new User("Complete Owner", "complete-owner@example.com");
            userRepository.save(owner);

            User assignee = new User("Complete Assignee", "complete-assignee@example.com");
            userRepository.save(assignee);

            Project project = owner.createProject("Backend");
            Task task = project.addTask("Implement login", "Add authentication");
            task.assignTo(assignee);
            task.startProgress();
            projectRepository.save(project);

            return new CompletedTaskIds(task.getId(), assignee.getId());
        });

        reset(notificationService);

        transactionTemplate.executeWithoutResult(status -> taskService.complete(ids.taskId()));

        verify(notificationService, never())
                .notifyTaskCompleted(any(Task.class), any(User.class));
    }

    @Test
    @Transactional
    void shouldNotCompleteTodoTask() {
        User owner = new User("Anna", "anna@example.com");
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
                IllegalStateException.class,
                () -> taskService.complete(taskId)
        );

        flushAndClear(entityManager);

        Task foundTask = taskRepository.findById(taskId)
                .orElseThrow();

        assertEquals(TaskStatus.TODO, foundTask.getStatus());
    }

    @Test
    void shouldKeepAssignmentWhenNotificationFailsAfterCommit() {
        AssignmentIds ids = transactionTemplate.execute(status -> {
            User owner = new User("Keep Assignment Owner", "keep-assignment-owner@example.com");
            userRepository.save(owner);

            User assignee = new User("Keep Assignment Assignee", "keep-assignment-assignee@example.com");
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
            User owner = new User("Rollback Transaction Owner", "rollback-transaction-owner@example.com");
            userRepository.save(owner);

            User assignee = new User("Rollback Transaction Assignee", "rollback-transaction-assignee@example.com");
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

    private record TaskAssignedPayload(String taskId, String assigneeId) {
    }

    private record TaskCompletedPayload(String taskId, String assigneeId) {
    }

    private record CompletedTaskIds(UUID taskId, UUID assigneeId) {
    }
}

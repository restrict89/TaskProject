package org.example.infrastructure.messaging.outbox;

import static org.example.testsupport.UserTestSupport.testUser;
import org.example.application.ProjectService;
import org.example.application.TaskService;
import org.example.domain.OutboxEvent;
import org.example.domain.Project;
import org.example.domain.Task;
import org.example.domain.User;
import org.example.infrastructure.messaging.notification.NotificationService;
import org.example.repository.OutboxEventRepository;
import org.example.repository.ProjectRepository;
import org.example.repository.TaskRepository;
import org.example.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.example.testsupport.TestRsaKeyConfig;
import org.springframework.context.annotation.Import;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.example.testsupport.JsonTestHelper.readPayload;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;

@SpringBootTest
@Import(TestRsaKeyConfig.class)
@Testcontainers
public class OutboxProcessorIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres =
            new PostgreSQLContainer<>("postgres:17-alpine");

    @Autowired
    private ProjectService projectService;

    @Autowired
    private TaskService taskService;

    @Autowired
    private OutboxProcessor outboxProcessor;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private OutboxEventRepository outboxEventRepository;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @MockitoBean
    private NotificationService notificationService;

    @BeforeEach
    void cleanDatabase() {
        transactionTemplate.executeWithoutResult(status -> {
            outboxEventRepository.deleteAllInBatch();
            taskRepository.deleteAllInBatch();
            projectRepository.deleteAllInBatch();
            userRepository.deleteAllInBatch();
        });
        reset(notificationService);
    }

    @Test
    void shouldProcessTaskAssignedOutboxEvent() {
        AssignmentIds ids = transactionTemplate.execute(status -> {
            User owner = testUser("Processor Owner", "processor-owner@example.com");
            userRepository.save(owner);

            User assignee = testUser("Processor Assignee", "processor-assignee@example.com");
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

        OutboxEvent unprocessedEvent = transactionTemplate.execute(status ->
                findOnlyTaskAssignedEvent(ids.taskId())
        );

        assertNull(unprocessedEvent.getProcessedAt());

        outboxProcessor.processPendingEvents();

        ArgumentCaptor<Task> taskCaptor = ArgumentCaptor.forClass(Task.class);
        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);

        verify(notificationService)
                .notifyTaskAssigned(taskCaptor.capture(), userCaptor.capture());

        assertEquals(ids.taskId(), taskCaptor.getValue().getId());
        assertEquals(ids.assigneeId(), userCaptor.getValue().getId());

        OutboxEvent processedEvent = transactionTemplate.execute(status ->
                outboxEventRepository.findById(unprocessedEvent.getId()).orElseThrow()
        );

        assertNotNull(processedEvent.getProcessedAt());
    }

    @Test
    void shouldKeepOutboxEventUnprocessedWhenNotificationFails() {
        AssignmentIds ids = transactionTemplate.execute(status -> {
            User owner = testUser("Retry Owner", "retry-owner@example.com");
            userRepository.save(owner);

            User assignee = testUser("Retry Assignee", "retry-assignee@example.com");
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

        OutboxEvent unprocessedEvent = transactionTemplate.execute(status ->
                findOnlyTaskAssignedEvent(ids.taskId())
        );

        assertNull(unprocessedEvent.getProcessedAt());

        doThrow(new RuntimeException("Email service unavailable"))
                .when(notificationService)
                .notifyTaskAssigned(any(Task.class), any(User.class));

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> outboxProcessor.processPendingEvents()
        );

        assertEquals("Email service unavailable", exception.getMessage());

        OutboxEvent retryableEvent = transactionTemplate.execute(status ->
                outboxEventRepository.findById(unprocessedEvent.getId()).orElseThrow()
        );

        assertNull(retryableEvent.getProcessedAt());
        assertEquals(1, outboxEventRepository.findTaskAssignedEvents(ids.taskId().toString()).size());
    }

    @Test
    void shouldKeepPreviouslyProcessedEventsWhenLaterNotificationFails() {
        AssignmentIds firstIds = createTaskAndAssign("First", "first");
        AssignmentIds secondIds = createTaskAndAssign("Second", "second");

        List<OutboxEvent> pendingEvents = transactionTemplate.execute(status ->
                outboxEventRepository.findByProcessedAtIsNullOrderByCreatedAtAscIdAsc()
        );

        assertEquals(2, pendingEvents.size());

        OutboxEvent firstEvent = pendingEvents.get(0);
        OutboxEvent secondEvent = pendingEvents.get(1);
        TaskAssignedPayload failingPayload = readPayload(
                secondEvent.getPayload(),
                TaskAssignedPayload.class
        );

        doAnswer(invocation -> {
            Task task = invocation.getArgument(0);
            if (task.getId().toString().equals(failingPayload.taskId())) {
                throw new RuntimeException("Email service unavailable");
            }
            return null;
        }).when(notificationService).notifyTaskAssigned(any(Task.class), any(User.class));

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> outboxProcessor.processPendingEvents()
        );

        assertEquals("Email service unavailable", exception.getMessage());

        OutboxEvent processedFirstEvent = transactionTemplate.execute(status ->
                outboxEventRepository.findById(firstEvent.getId()).orElseThrow()
        );
        OutboxEvent retryableSecondEvent = transactionTemplate.execute(status ->
                outboxEventRepository.findById(secondEvent.getId()).orElseThrow()
        );

        assertNotNull(processedFirstEvent.getProcessedAt());
        assertNull(retryableSecondEvent.getProcessedAt());
        assertEquals(1, outboxEventRepository.findTaskAssignedEvents(firstIds.taskId().toString()).size());
        assertEquals(1, outboxEventRepository.findTaskAssignedEvents(secondIds.taskId().toString()).size());
    }

    @Test
    void shouldContinueProcessingAfterOneEventFails() {
        AssignmentIds firstIds = createTaskAndAssign("First", "first");
        AssignmentIds secondIds = createTaskAndAssign("Second", "second");
        AssignmentIds thirdIds = createTaskAndAssign("Third", "third");

        List<OutboxEvent> pendingEvents = transactionTemplate.execute(status ->
                outboxEventRepository.findByProcessedAtIsNullOrderByCreatedAtAscIdAsc()
        );

        assertEquals(3, pendingEvents.size());

        UUID firstEventId = pendingEvents.get(0).getId();
        UUID secondEventId = pendingEvents.get(1).getId();
        UUID thirdEventId = pendingEvents.get(2).getId();
        TaskAssignedPayload failingPayload = readPayload(
                pendingEvents.get(1).getPayload(),
                TaskAssignedPayload.class
        );
        UUID failingTaskId = UUID.fromString(failingPayload.taskId());

        doThrow(new RuntimeException("Email service unavailable"))
                .when(notificationService)
                .notifyTaskAssigned(
                        argThat(task -> task != null && task.getId().equals(failingTaskId)),
                        any(User.class)
                );

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> outboxProcessor.processPendingEvents()
        );

        assertEquals("Email service unavailable", exception.getMessage());

        List<OutboxEvent> reloadedEvents = transactionTemplate.execute(status -> List.of(
                outboxEventRepository.findById(firstEventId).orElseThrow(),
                outboxEventRepository.findById(secondEventId).orElseThrow(),
                outboxEventRepository.findById(thirdEventId).orElseThrow()
        ));

        OutboxEvent firstEvent = reloadedEvents.get(0);
        OutboxEvent secondEvent = reloadedEvents.get(1);
        OutboxEvent thirdEvent = reloadedEvents.get(2);

        assertNotNull(firstEvent.getProcessedAt());
        assertNull(secondEvent.getProcessedAt());
        assertNotNull(thirdEvent.getProcessedAt());
        assertEquals(1, outboxEventRepository.findTaskAssignedEvents(firstIds.taskId().toString()).size());
        assertEquals(1, outboxEventRepository.findTaskAssignedEvents(secondIds.taskId().toString()).size());
        assertEquals(1, outboxEventRepository.findTaskAssignedEvents(thirdIds.taskId().toString()).size());
    }

    private AssignmentIds createTaskAndAssign(String name, String emailPrefix) {
        AssignmentIds ids = transactionTemplate.execute(status -> {
            User owner = testUser(name + " Owner", emailPrefix + "-owner@example.com");
            userRepository.save(owner);

            User assignee = testUser(name + " Assignee", emailPrefix + "-assignee@example.com");
            userRepository.save(assignee);

            Project project = owner.createProject("Backend");
            projectRepository.save(project);

            UUID taskId = projectService.addTask(
                    project.getId(),
                    "Implement login " + name,
                    "Add authentication"
            );

            return new AssignmentIds(taskId, assignee.getId());
        });

        transactionTemplate.executeWithoutResult(status ->
                taskService.assign(ids.taskId(), ids.assigneeId())
        );

        return ids;
    }

    private OutboxEvent findOnlyTaskAssignedEvent(UUID taskId) {
        List<OutboxEvent> events =
                outboxEventRepository.findTaskAssignedEvents(taskId.toString());

        assertEquals(1, events.size());

        return events.getFirst();
    }

    private record AssignmentIds(UUID taskId, UUID assigneeId) {
    }

    private record TaskAssignedPayload(String taskId, String assigneeId, java.time.Instant occurredAt) {
    }
}

package org.example.application;

import static org.example.testsupport.UserTestSupport.testUser;

import jakarta.persistence.EntityManager;
import org.example.domain.OutboxEvent;
import org.example.domain.Project;
import org.example.domain.Task;
import org.example.domain.User;
import org.example.repository.OutboxEventRepository;
import org.example.repository.ProjectRepository;
import org.example.repository.TaskRepository;
import org.example.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.example.testsupport.TestRsaKeyConfig;
import org.springframework.context.annotation.Import;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;

@SpringBootTest
@Import(TestRsaKeyConfig.class)
@Testcontainers
public class TaskServiceOutboxRollbackTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres =
            new PostgreSQLContainer<>("postgres:17-alpine");

    @Autowired
    private TaskService taskService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @MockitoBean
    private OutboxEventRepository outboxEventRepository;

    @Test
    void shouldRollbackAssignmentWhenOutboxSaveFails() {
        AssignmentIds ids = transactionTemplate.execute(status -> {
            User owner = testUser("Outbox Rollback Owner", "outbox-rollback-owner@example.com");
            userRepository.save(owner);

            User assignee = testUser("Outbox Rollback Assignee", "outbox-rollback-assignee@example.com");
            userRepository.save(assignee);

            Project project = owner.createProject("Backend");
            Task task = project.addTask("Implement login", "Add authentication");
            projectRepository.save(project);

            return new AssignmentIds(task.getId(), assignee.getId());
        });

        doThrow(new RuntimeException("Outbox save failed"))
                .when(outboxEventRepository)
                .save(any(OutboxEvent.class));

        assertThrows(
                RuntimeException.class,
                () -> transactionTemplate.executeWithoutResult(status ->
                        taskService.assign(ids.taskId(), ids.assigneeId())
                )
        );

        transactionTemplate.executeWithoutResult(status -> {
            Task foundTask = taskRepository.findById(ids.taskId())
                    .orElseThrow();

            assertNull(foundTask.getAssignee());
            assertEquals(0L, countTaskAssignedOutboxEvents(ids.taskId()));
        });
    }

    @Test
    void shouldRollbackCompletionWhenOutboxSaveFails() {
        UUID taskId = transactionTemplate.execute(status -> {
            User owner = userRepository.save(testUser("Owner", "completion-rollback@example.com"));
            Project project = owner.createProject("Backend");
            Task task = project.addTask("Complete task", "Check atomic outbox write");
            task.assignTo(owner);
            task.startProgress();
            projectRepository.save(project);
            return task.getId();
        });

        doThrow(new RuntimeException("Outbox save failed"))
                .when(outboxEventRepository).save(any(OutboxEvent.class));

        assertThrows(RuntimeException.class, () -> taskService.complete(taskId));

        transactionTemplate.executeWithoutResult(status -> {
            assertEquals(org.example.domain.TaskStatus.IN_PROGRESS,
                    taskRepository.findById(taskId).orElseThrow().getStatus());
            Number count = (Number) entityManager.createNativeQuery("""
                    SELECT COUNT(*) FROM outbox_events
                    WHERE event_type = 'TASK_COMPLETED' AND payload ->> 'taskId' = :taskId
                    """)
                    .setParameter("taskId", taskId.toString())
                    .getSingleResult();
            assertEquals(0L, count.longValue());
        });
    }

    private long countTaskAssignedOutboxEvents(UUID taskId) {
        Number result = (Number) entityManager.createNativeQuery("""
                        SELECT COUNT(*)
                        FROM outbox_events
                        WHERE event_type = 'TASK_ASSIGNED'
                          AND payload ->> 'taskId' = :taskId
                        """)
                .setParameter("taskId", taskId.toString())
                .getSingleResult();

        return result.longValue();
    }

    private record AssignmentIds(UUID taskId, UUID assigneeId) {
    }
}

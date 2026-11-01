package org.example.application;

import org.example.domain.Project;
import org.example.domain.Task;
import org.example.exception.ProjectNotFoundException;
import org.example.repository.IdempotencyRecordRepository;
import org.example.repository.ProjectRepository;
import org.example.repository.TaskRepository;
import org.example.repository.UserRepository;
import org.example.testsupport.TestRsaKeyConfig;
import org.example.testsupport.UserTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.UUID;
import java.util.concurrent.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Testcontainers
@Import(TestRsaKeyConfig.class)
@ActiveProfiles("event-test")
class IdempotentTaskCreationIT {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17-alpine");

    @Autowired
    private IdempotencyRecordRepository idempotencyRecordRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @Autowired
    private TaskService taskService;

    @Test
    void shouldReturnSameTaskForRepeatedRequest() {
        Project project = transactionTemplate.execute(status -> {
            var user = userRepository.save(UserTestSupport.testUser(
                    "Task owner", "idempotency-" + UUID.randomUUID() + "@example.com"));
            return projectRepository.save(user.createProject("Idempotent task creation"));
        });

        String idempotencyKey = UUID.randomUUID().toString();
        String requestHash = "a".repeat(64);
        String title = "Create task once";
        String description = "Repeated requests must return the same task";

        var first = taskService.createTask(
                idempotencyKey, requestHash, project.getId(), title, description);
        var second = taskService.createTask(
                idempotencyKey, requestHash, project.getId(), title, description);

        assertThat(first.getId()).isEqualTo(second.getId());
        assertThat(idempotencyRecordRepository.existsById(idempotencyKey)).isTrue();

        assertThat(taskRepository.countByProjectId(project.getId()))
                .isEqualTo(1);
    }

    @Test
    void shouldRejectSameIdempotencyKeyWithDifferentRequestHash() {
        Project project = transactionTemplate.execute(status -> {
            var user = userRepository.save(UserTestSupport.testUser(
                    "Task owner", "idempotency-" + UUID.randomUUID() + "@example.com"));
            return projectRepository.save(user.createProject("Idempotency hash mismatch"));
        });

        String idempotencyKey = UUID.randomUUID().toString();
        String firstHash = "a".repeat(64);
        String secondHash = "b".repeat(64);
        String title = "Create task once";
        String description = "Reject reuse of the key with a different request hash";

        taskService.createTask(
                idempotencyKey, firstHash, project.getId(), title, description);

        assertThatThrownBy(() -> taskService.createTask(
                idempotencyKey, secondHash, project.getId(), title, description))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Request hash mismatch");

        assertThat(taskRepository.countByProjectId(project.getId()))
                .isEqualTo(1);
    }

    @Test
    void shouldCreateOnlyOneTaskForConcurrentRequests() throws Exception {
        Project project = transactionTemplate.execute(status -> {
            var user = userRepository.save(UserTestSupport.testUser(
                    "Task owner", "idempotency-" + UUID.randomUUID() + "@example.com"));
            return projectRepository.save(user.createProject("Concurrent task creation"));
        });

        String idempotencyKey = UUID.randomUUID().toString();
        String requestHash = "a".repeat(64);
        String title = "Create task once";
        String description = "Concurrent requests must return the same task";

        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch startLatch = new CountDownLatch(1);
        Callable<Task> request = () -> {
            startLatch.await();

            return taskService.createTask(
                    idempotencyKey,
                    requestHash,
                    project.getId(),
                    title,
                    description
            );
        };

        try {
            Future<Task> first = executor.submit(request);
            Future<Task> second = executor.submit(request);

            // Разрешаем обоим потокам продолжить выполнение
            startLatch.countDown();

            Task firstTask = first.get(10, TimeUnit.SECONDS);
            Task secondTask = second.get(10, TimeUnit.SECONDS);

            assertThat(firstTask.getId()).isEqualTo(secondTask.getId());
            assertThat(taskRepository.countByProjectId(project.getId()))
                    .isEqualTo(1);
        } finally {
            startLatch.countDown();
            executor.shutdownNow();
        }
    }

    @Test
    void shouldAllowRetryAfterTransactionRollback() {
        Project project = transactionTemplate.execute(status -> {
            var user = userRepository.save(UserTestSupport.testUser(
                    "Task owner", "idempotency-" + UUID.randomUUID() + "@example.com"));
            return projectRepository.save(user.createProject("Retry after rollback"));
        });

        String idempotencyKey = UUID.randomUUID().toString();
        String requestHash = "a".repeat(64);
        String title = "Create task after rollback";
        String description = "Failed requests must not retain the idempotency key";
        UUID nonexistentProjectId = UUID.randomUUID();

        assertThatThrownBy(() -> taskService.createTask(
                idempotencyKey, requestHash, nonexistentProjectId, title, description))
                .isInstanceOf(ProjectNotFoundException.class);

        assertThat(idempotencyRecordRepository.existsById(idempotencyKey))
                .isFalse();

        Task task = taskService.createTask(
                idempotencyKey,
                requestHash,
                project.getId(),
                title,
                description
        );
        assertThat(task.getId()).isNotNull();
        assertThat(idempotencyRecordRepository.existsById(idempotencyKey)).isTrue();
        assertThat(taskRepository.countByProjectId(project.getId())).isEqualTo(1);
    }
}

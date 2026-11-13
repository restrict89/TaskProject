package org.example.application.command;

import org.example.application.TaskService;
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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.Duration;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

@SpringBootTest
@Testcontainers
@ActiveProfiles("event-test")
@Import(TestRsaKeyConfig.class)
class IdempotentCommandExecutorIT {
    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17-alpine");

    @Autowired private IdempotentCommandExecutor commandExecutor;
    @Autowired private CommandHandlerRegistry registry;
    @Autowired private TaskService taskService;
    @Autowired private UserRepository userRepository;
    @Autowired private ProjectRepository projectRepository;
    @Autowired private TaskRepository taskRepository;
    @Autowired private TransactionTemplate transactionTemplate;
    @Autowired private JdbcTemplate jdbcTemplate;

    @Test
    void shouldRegisterBothCommandHandlers() {
        assertThat(registry.getHandler(AssignTaskCommand.class))
                .isInstanceOf(AssignTaskCommandHandler.class);
        assertThat(registry.getHandler(CompleteTaskCommand.class))
                .isInstanceOf(CompleteTaskCommandHandler.class);
    }

    @Test
    void shouldExecuteHandlerOnlyOnceForConcurrentCommands() throws Exception {
        AssignTaskCommand command = createCommand();
        var handler = new AssignTaskCommandHandler(taskService);
        var calls = new AtomicInteger();
        var registered = new CountDownLatch(1);
        var releaseFirst = new CountDownLatch(1);
        var threads = Executors.newFixedThreadPool(2);

        try {
            var first = threads.submit(() -> commandExecutor.execute(command, handlerFor(current -> {
                calls.incrementAndGet();
                registered.countDown();
                awaitRelease(releaseFirst);
                handler.handle(current);
            })));
            assertThat(registered.await(10, TimeUnit.SECONDS)).isTrue();

            var second = threads.submit(() -> commandExecutor.execute(command, handlerFor(current -> {
                calls.incrementAndGet();
                handler.handle(current);
            })));

            // Observe the actual PostgreSQL conflict while the first transaction is open.
            await().atMost(Duration.ofSeconds(10)).untilAsserted(() ->
                    assertThat(jdbcTemplate.queryForObject("""
                            SELECT count(*) FROM pg_stat_activity
                            WHERE datname = current_database()
                              AND wait_event_type = 'Lock'
                              AND query LIKE 'INSERT INTO processed_commands%'
                            """, Long.class)).isEqualTo(1L));

            releaseFirst.countDown();
            first.get(20, TimeUnit.SECONDS);
            second.get(20, TimeUnit.SECONDS);

            assertThat(calls.get()).isEqualTo(1);
            assertThat(registrations(command)).isEqualTo(1L);
            assertAssignedOnce(command);
        } finally {
            releaseFirst.countDown();
            threads.shutdownNow();
            assertThat(threads.awaitTermination(10, TimeUnit.SECONDS)).isTrue();
        }
    }

    @Test
    void shouldRollbackRegistrationAndBusinessChangesAndAllowRetry() {
        AssignTaskCommand command = createCommand();
        var handler = new AssignTaskCommandHandler(taskService);

        assertThatThrownBy(() -> commandExecutor.execute(command, handlerFor(current -> {
            handler.handle(current);
            taskRepository.flush();
            throw new IllegalStateException("Failure after assignment");
        }))).isInstanceOf(IllegalStateException.class)
                .hasMessage("Failure after assignment");

        assertThat(registrations(command)).isZero();
        assertThat(taskRepository.findByIdWithProjectAndAssignee(command.taskId())
                .orElseThrow().getAssignee()).isNull();
        assertThat(assignmentEvents(command)).isZero();

        commandExecutor.execute(command, handler);

        assertThat(registrations(command)).isEqualTo(1L);
        assertAssignedOnce(command);
    }

    private static CommandHandler<AssignTaskCommand> handlerFor(Consumer<AssignTaskCommand> action) {
        return new CommandHandler<>() {
            @Override
            public Class<AssignTaskCommand> commandType() {
                return AssignTaskCommand.class;
            }

            @Override
            public void handle(AssignTaskCommand command) {
                action.accept(command);
            }
        };
    }

    private AssignTaskCommand createCommand() {
        return transactionTemplate.execute(status -> {
            var user = userRepository.save(UserTestSupport.testUser(
                    "Command user", "command-" + UUID.randomUUID() + "@example.com"));
            var project = projectRepository.save(user.createProject("Command test"));
            var task = project.addTask("Assign once", "Command transaction");
            return new AssignTaskCommand(UUID.randomUUID(), task.getId(), user.getId());
        });
    }

    private long registrations(AssignTaskCommand command) {
        return jdbcTemplate.queryForObject(
                "SELECT count(*) FROM processed_commands WHERE command_id = ?",
                Long.class, command.commandId());
    }

    private long assignmentEvents(AssignTaskCommand command) {
        return jdbcTemplate.queryForObject("""
                SELECT count(*) FROM outbox_events
                WHERE event_type = 'TASK_ASSIGNED' AND payload ->> 'taskId' = ?
                """, Long.class, command.taskId().toString());
    }

    private void assertAssignedOnce(AssignTaskCommand command) {
        var task = taskRepository.findByIdWithProjectAndAssignee(command.taskId()).orElseThrow();
        assertThat(task.getAssignee().getId()).isEqualTo(command.assigneeId());
        assertThat(assignmentEvents(command)).isEqualTo(1L);
    }

    private static void awaitRelease(CountDownLatch latch) {
        try {
            if (!latch.await(20, TimeUnit.SECONDS)) {
                throw new IllegalStateException("Timed out waiting for transaction release");
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while waiting for transaction release", exception);
        }
    }
}

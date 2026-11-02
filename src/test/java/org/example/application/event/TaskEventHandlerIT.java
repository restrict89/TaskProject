package org.example.application.event;

import org.example.repository.UserRepository;
import org.example.repository.ProjectRepository;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.example.infrastructure.messaging.notification.NotificationService;
import org.mockito.ArgumentCaptor;
import org.example.domain.Task;
import org.example.domain.User;
import org.mockito.Mockito;
import org.example.testsupport.UserTestSupport;

import org.example.domain.ProcessedEvent;
import org.example.repository.ProcessedEventRepository;
import org.example.testsupport.TestRsaKeyConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Example;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.UUID;
import java.util.concurrent.*;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Import(TestRsaKeyConfig.class)
@Testcontainers
@ActiveProfiles("event-test")
class TaskEventHandlerIT {
    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17-alpine");

    @Autowired
    private TaskEventHandler taskEventHandler;

    @Autowired
    private ProcessedEventRepository processedEventRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @MockitoBean
    private NotificationService notificationService;

    @Test
    void shouldNotifyTaskCompletedOnlyOnceAcrossSeparateTransactions() {
        TaskCompletedEvent event = createEvent(UUID.randomUUID());

        taskEventHandler.handle(event);
        taskEventHandler.handle(event);

        var taskCaptor = ArgumentCaptor.forClass(Task.class);
        var assigneeCaptor = ArgumentCaptor.forClass(User.class);
        Mockito.verify(notificationService, Mockito.times(1))
                .notifyTaskCompleted(taskCaptor.capture(), assigneeCaptor.capture());
        assertThat(taskCaptor.getValue().getId()).isEqualTo(event.taskId());
        assertThat(assigneeCaptor.getValue().getId()).isEqualTo(event.assigneeId());
        Mockito.verifyNoMoreInteractions(notificationService);
        assertThat(processedEventRepository.count(Example.of(new ProcessedEvent(event.eventId()))))
                .isEqualTo(1L);
    }

    @Test
    void shouldRegisterEventOnlyOnceAcrossSeparateTransactions() {
        UUID eventId = UUID.fromString("f514e6a2-95fb-4ddc-990f-146a8e147baa");
        TaskCompletedEvent event = createEvent(eventId);
        assertThat(processedEventRepository.existsById(eventId)).isFalse();

        taskEventHandler.handle(event);

        ProcessedEvent first = processedEventRepository.findById(eventId).orElseThrow();
        assertThat(first.getProcessedAt()).isNotNull();

        taskEventHandler.handle(event);

        assertThat(processedEventRepository.count(Example.of(new ProcessedEvent(eventId))))
                .isEqualTo(1L);
        ProcessedEvent second = processedEventRepository.findById(eventId).orElseThrow();
        assertThat(second.getProcessedAt()).isEqualTo(first.getProcessedAt());
    }

    @Test
    void shouldRegisterEventOnlyOnceWhenProcessedConcurrently() throws Exception {
        UUID eventId = UUID.randomUUID();
        TaskCompletedEvent event = createEvent(eventId);
        assertThat(processedEventRepository.existsById(eventId)).isFalse();

        ExecutorService executor = Executors.newFixedThreadPool(2);

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        Callable<Void> task = () -> {
            ready.countDown(); // Поток готов
            start.await();     // Ждём разрешения начать

            taskEventHandler.handle(event);

            return null;
        };

        try {
            Future<Void> first = executor.submit(task);
            Future<Void> second = executor.submit(task);

            assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();       // Ждём готовности обоих потоков
            start.countDown();   // Разрешаем обоим продолжить

            first.get(10, TimeUnit.SECONDS);
            second.get(10, TimeUnit.SECONDS);

        } finally {
            start.countDown();
            executor.shutdownNow();
        }

        ProcessedEvent saved = processedEventRepository.findById(eventId)
                .orElseThrow();

        assertThat(saved.getProcessedAt()).isNotNull();
    }

    private TaskCompletedEvent createEvent(UUID eventId) {
        return transactionTemplate.execute(status -> {
            var assignee = userRepository.save(UserTestSupport.testUser(
                    "Assignee", "handler-" + UUID.randomUUID() + "@example.com"));
            var project = assignee.createProject("Event processing test");
            var task = project.addTask("Complete task", "Verify notification deduplication");
            task.assignTo(assignee);
            task.startProgress();
            task.complete();
            projectRepository.save(project);
            return new TaskCompletedEvent(eventId, task.getId(), assignee.getId());
        });
    }

}

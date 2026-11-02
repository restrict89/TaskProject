package org.example.infrastructure.messaging.kafka.consumer;

import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.example.repository.UserRepository;
import org.example.repository.ProjectRepository;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;
import org.springframework.transaction.support.TransactionTemplate;
import org.example.testsupport.UserTestSupport;

import org.apache.kafka.clients.admin.Admin;
import org.apache.kafka.clients.admin.AdminClientConfig;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.common.TopicPartition;
import org.example.application.event.TaskCompletedEvent;
import org.example.domain.ProcessedEvent;
import org.example.domain.Task;
import org.example.domain.User;
import org.example.infrastructure.messaging.notification.NotificationService;
import org.example.repository.ProcessedEventRepository;
import org.example.testsupport.TestRsaKeyConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Example;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.kafka.KafkaContainer;

import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@SpringBootTest
@Import({TestRsaKeyConfig.class, TaskEventConsumerIT.TopicConfig.class})
@Testcontainers
@ActiveProfiles({"event-test", "kafka-test"})
class TaskEventConsumerIT {
    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17-alpine");

    @Container
    static KafkaContainer kafka = new KafkaContainer("apache/kafka:4.1.1");

    @DynamicPropertySource
    static void kafkaProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.kafka.bootstrap-servers", kafka::getBootstrapServers);
    }

    @Autowired
    private KafkaTemplate<String, TaskCompletedEvent> kafkaTemplate;

    @Autowired
    private ProcessedEventRepository processedEventRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @Autowired
    private ConsumerFactory<String, TaskCompletedEvent> consumerFactory;

    @MockitoBean
    private NotificationService notificationService;

    @Test
    void shouldPublishEventToDltAfterRetries() throws Exception {
        doThrow(new RuntimeException("Notification service unavailable"))
                .when(notificationService)
                .notifyTaskCompleted(any(Task.class), any(User.class));

        TaskCompletedEvent event = createEvent(UUID.randomUUID());

        SendResult<String, TaskCompletedEvent> sent = kafkaTemplate
                .send("task-events", event.taskId().toString(), event)
                .get(20, TimeUnit.SECONDS);

        assertThat(sent.getRecordMetadata().topic()).isEqualTo("task-events");

        Map<String, Object> props = new HashMap<>(
                consumerFactory.getConfigurationProperties()
        );

        props.put(
                ConsumerConfig.AUTO_OFFSET_RESET_CONFIG,
                "earliest"
        );

        ConsumerFactory<String, TaskCompletedEvent> dltConsumerFactory =
                new DefaultKafkaConsumerFactory<>(props);

        try (Consumer<String, TaskCompletedEvent> dltConsumer =
                     dltConsumerFactory.createConsumer(
                             "task-dlt-test-" + UUID.randomUUID(),
                             "dlt-test"
                     )) {

            dltConsumer.subscribe(List.of("task-events.DLT"));

            await().alias("DLT message with eventId " + event.eventId())
                    .pollInSameThread()
                    .atMost(Duration.ofSeconds(30))
                    .until(() -> {
                        var records = dltConsumer.poll(Duration.ofMillis(500));
                        for (var record : records) {
                            if (record.value() != null
                                    && event.eventId().equals(record.value().eventId())) {
                                return true;
                            }
                        }
                        return false;
                    });

            verify(notificationService, times(4))
                    .notifyTaskCompleted(any(Task.class), any(User.class));
        }

        assertThat(processedEventRepository.existsById(event.eventId()))
                .isFalse();
    }

    @Test
    void shouldProcessDuplicateKafkaMessagesOnlyOnce() throws Exception {
        UUID eventId = UUID.fromString("661828b9-935c-436c-adf7-50703ce69992");
        TaskCompletedEvent event = createEvent(eventId);
        assertThat(processedEventRepository.existsById(eventId)).isFalse();

        try (Admin admin = Admin.create(Map.of(
                AdminClientConfig.BOOTSTRAP_SERVERS_CONFIG, kafka.getBootstrapServers()))) {
            SendResult<String, TaskCompletedEvent> first = kafkaTemplate
                    .send("task-events", event.taskId().toString(), event).get(20, TimeUnit.SECONDS);
            awaitCommit(admin, first);
            ProcessedEvent saved = processedEventRepository.findById(eventId).orElseThrow();
            assertThat(saved.getProcessedAt()).isNotNull();

            SendResult<String, TaskCompletedEvent> second = kafkaTemplate
                    .send("task-events", event.taskId().toString(), event).get(20, TimeUnit.SECONDS);
            assertThat(second.getRecordMetadata().offset()).isGreaterThan(first.getRecordMetadata().offset());
            awaitCommit(admin, second);

            assertThat(processedEventRepository.count(Example.of(new ProcessedEvent(eventId)))).isEqualTo(1L);
            assertThat(processedEventRepository.findById(eventId).orElseThrow().getProcessedAt())
                    .isEqualTo(saved.getProcessedAt());
        }
    }

    private static void awaitCommit(Admin admin, SendResult<String, TaskCompletedEvent> sent) {
        var metadata = sent.getRecordMetadata();
        TopicPartition partition = new TopicPartition(metadata.topic(), metadata.partition());
        // With auto-commit disabled and RECORD acknowledgment, commit follows listener completion.
        await().atMost(Duration.ofSeconds(30)).pollInterval(Duration.ofMillis(200)).untilAsserted(() -> {
            var offsets = admin.listConsumerGroupOffsets("task-notifications")
                    .partitionsToOffsetAndMetadata().get(5, TimeUnit.SECONDS);
            assertThat(offsets).containsKey(partition);
            assertThat(offsets.get(partition).offset()).isGreaterThanOrEqualTo(metadata.offset() + 1);
        });
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class TopicConfig {
        @Bean
        NewTopic taskEventsTopic() {
            return new NewTopic("task-events", 1, (short) 1);
        }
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

package org.example.application.concurency;

import org.example.application.concurency.dto.ProjectSummary;
import org.example.repository.ProjectRepository;
import org.example.repository.UserRepository;
import org.example.testsupport.TestRsaKeyConfig;
import org.example.testsupport.UserTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.UUID;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Testcontainers
@ActiveProfiles("event-test")
@Import(TestRsaKeyConfig.class)
class TaskMetricsServiceIntegrationTest {
    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17-alpine");

    @Autowired
    private TaskMetricsService taskMetricsService;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private ProjectRepository projectRepository;
    @Autowired
    private TransactionTemplate transactionTemplate;
    @Autowired
    @Qualifier("readOnlyTransactionTemplate")
    private TransactionTemplate readOnlyTransactionTemplate;

    @Test
    void shouldWriteWithDefaultTemplateAndReadSummaryAsynchronously() throws Exception {
        assertThat(transactionTemplate.isReadOnly()).isFalse();
        assertThat(readOnlyTransactionTemplate.isReadOnly()).isTrue();
        assertThat(transactionTemplate).isNotSameAs(readOnlyTransactionTemplate);

        ProjectSummary expected = transactionTemplate.execute(status -> {
            var user = userRepository.save(UserTestSupport.testUser(
                    "Anna", "metrics-" + UUID.randomUUID() + "@example.com"));
            var project = projectRepository.save(user.createProject("Metrics project"));
            return new ProjectSummary(project.getId(), project.getName(), user.getName());
        });
        UUID ownerId = readOnlyTransactionTemplate.execute(status ->
                projectRepository.findById(expected.projectId()).orElseThrow().getOwner().getId());

        ProjectSummary result = taskMetricsService.getProjectSummary(expected.projectId(), ownerId)
                .get(10, TimeUnit.SECONDS);

        assertThat(result).isEqualTo(expected);
    }
}

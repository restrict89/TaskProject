package org.example.infrastructure.messaging.notification;

import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.retry.RetryRegistry;
import org.example.testsupport.TestRsaKeyConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.HttpServerErrorException;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.ExpectedCount.times;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;

@SpringBootTest
@ActiveProfiles("event-test")
@Testcontainers
@Import({TestRsaKeyConfig.class, NotificationClientRetryTest.ClientTestConfig.class})
class NotificationClientRetryTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17-alpine");

    @Autowired
    private NotificationClient notificationClient;

    @Autowired
    private MockRestServiceServer mockServer;

    @Autowired
    private CircuitBreakerRegistry circuitBreakerRegistry;

    @Autowired
    private RetryRegistry retryRegistry;

    @BeforeEach
    void resetMockServer() {
        mockServer.reset();
        circuitBreakerRegistry.circuitBreaker("notificationService").reset();
    }

    @Test
    void shouldRetryTwiceAndSucceedAfterServiceUnavailable() {
        UUID taskId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        String body = """
                {"taskId": "%s", "userId": "%s"}
                """.formatted(taskId, userId);

        for (HttpStatus status : new HttpStatus[]{
                HttpStatus.SERVICE_UNAVAILABLE, HttpStatus.SERVICE_UNAVAILABLE, HttpStatus.OK}) {
            mockServer.expect(requestTo("http://localhost:8081/api/notifications/task-completed"))
                    .andExpect(method(HttpMethod.POST))
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                    .andExpect(content().json(body))
                    .andRespond(withStatus(status));
        }

        assertThatCode(() -> notificationClient.sendTaskCompleted(taskId, userId))
                .doesNotThrowAnyException();

        mockServer.verify();
    }

    @Test
    void shouldRecordOneSuccessfulCallAfterRetry() {
        CircuitBreaker circuitBreaker = circuitBreakerRegistry.circuitBreaker("notificationService");
        assertThat(retryRegistry.retry("notificationService").getRetryConfig().getMaxAttempts())
                .isEqualTo(3);
        assertThat(circuitBreaker.getState()).isEqualTo(CircuitBreaker.State.CLOSED);

        UUID taskId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        String body = """
                {"taskId": "%s", "userId": "%s"}
                """.formatted(taskId, userId);

        for (HttpStatus status : new HttpStatus[]{
                HttpStatus.SERVICE_UNAVAILABLE, HttpStatus.SERVICE_UNAVAILABLE, HttpStatus.OK}) {
            mockServer.expect(requestTo("http://localhost:8081/api/notifications/task-completed"))
                    .andExpect(method(HttpMethod.POST))
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                    .andExpect(content().json(body))
                    .andRespond(withStatus(status));
        }

        notificationClient.sendTaskCompleted(taskId, userId);

        assertThat(circuitBreaker.getMetrics().getNumberOfSuccessfulCalls()).isEqualTo(1);
        assertThat(circuitBreaker.getMetrics().getNumberOfFailedCalls()).isZero();
        mockServer.verify();
    }

    @Test
    void shouldThrowExceptionAfterThreeFailedAttempts() {
        UUID taskId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        String body = """
                {"taskId": "%s", "userId": "%s"}
                """.formatted(taskId, userId);

        mockServer.expect(times(3), requestTo("http://localhost:8081/api/notifications/task-completed"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(content().json(body))
                .andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));

        assertThatThrownBy(() -> notificationClient.sendTaskCompleted(taskId, userId))
                .isInstanceOf(HttpServerErrorException.ServiceUnavailable.class);

        mockServer.verify();
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class ClientTestConfig {

        @Bean
        RestClient.Builder notificationTestBuilder() {
            return RestClient.builder().baseUrl("http://localhost:8081");
        }

        @Bean
        MockRestServiceServer mockServer(
                @Qualifier("notificationTestBuilder") RestClient.Builder builder
        ) {
            return MockRestServiceServer.bindTo(builder).build();
        }

        @Bean
        @Primary
        RestClient testNotificationRestClient(
                @Qualifier("notificationTestBuilder") RestClient.Builder builder,
                MockRestServiceServer mockServer
        ) {
            return builder.build();
        }
    }
}

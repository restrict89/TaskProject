package org.example.infrastructure.messaging.notification;

import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.retry.RetryRegistry;
import org.example.testsupport.TestRsaKeyConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.HttpServerErrorException;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.ExpectedCount.times;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;

@SpringBootTest
@ActiveProfiles({"event-test", "circuitbreaker-test"})
@Testcontainers
@Import({TestRsaKeyConfig.class, NotificationClientRetryTest.ClientTestConfig.class})
class NotificationClientCircuitBreakerTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17-alpine");

    @Autowired
    private NotificationClient notificationClient;

    @Autowired
    private CircuitBreakerRegistry circuitBreakerRegistry;

    @Autowired
    private RetryRegistry retryRegistry;

    @Autowired
    private MockRestServiceServer mockServer;

    @BeforeEach
    void resetState() {
        mockServer.reset();
        circuitBreakerRegistry.circuitBreaker("notificationService").reset();
    }

    @Test
    void shouldCloseCircuitBreakerAfterTwoSuccessfulHalfOpenCalls() {
        CircuitBreaker circuitBreaker = circuitBreakerRegistry.circuitBreaker("notificationService");
        assertThat(retryRegistry.retry("notificationService").getRetryConfig().getMaxAttempts())
                .isEqualTo(1);
        circuitBreaker.transitionToOpenState();
        assertThat(circuitBreaker.getState()).isEqualTo(CircuitBreaker.State.OPEN);

        circuitBreaker.transitionToHalfOpenState();

        assertThat(circuitBreaker.getState()).isEqualTo(CircuitBreaker.State.HALF_OPEN);

        UUID taskId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        mockServer.expect(times(2), requestTo("http://localhost:8081/api/notifications/task-completed"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withStatus(HttpStatus.OK));

        notificationClient.sendTaskCompleted(taskId, userId);
        assertThat(circuitBreaker.getState()).isEqualTo(CircuitBreaker.State.HALF_OPEN);

        notificationClient.sendTaskCompleted(taskId, userId);
        assertThat(circuitBreaker.getState()).isEqualTo(CircuitBreaker.State.CLOSED);

        mockServer.verify();
    }

    @Test
    void shouldReopenCircuitBreakerWhenHalfOpenFailureRateReachesThreshold() {
        CircuitBreaker circuitBreaker = circuitBreakerRegistry.circuitBreaker("notificationService");
        assertThat(retryRegistry.retry("notificationService").getRetryConfig().getMaxAttempts())
                .isEqualTo(1);
        assertThat(circuitBreaker.getCircuitBreakerConfig().getFailureRateThreshold()).isEqualTo(50f);
        assertThat(circuitBreaker.getCircuitBreakerConfig().getPermittedNumberOfCallsInHalfOpenState())
                .isEqualTo(2);
        circuitBreaker.transitionToOpenState();
        circuitBreaker.transitionToHalfOpenState();
        assertThat(circuitBreaker.getState()).isEqualTo(CircuitBreaker.State.HALF_OPEN);

        UUID taskId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        mockServer.expect(requestTo("http://localhost:8081/api/notifications/task-completed"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));
        mockServer.expect(requestTo("http://localhost:8081/api/notifications/task-completed"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withStatus(HttpStatus.OK));

        assertThatThrownBy(() -> notificationClient.sendTaskCompleted(taskId, userId))
                .isInstanceOf(HttpServerErrorException.ServiceUnavailable.class);
        assertThat(circuitBreaker.getState()).isEqualTo(CircuitBreaker.State.HALF_OPEN);

        notificationClient.sendTaskCompleted(taskId, userId);
        assertThat(circuitBreaker.getState()).isEqualTo(CircuitBreaker.State.OPEN);

        mockServer.verify();
    }

    @Test
    void shouldOpenCircuitBreakerAfterFiveFailedCalls() {
        CircuitBreaker circuitBreaker = circuitBreakerRegistry.circuitBreaker("notificationService");
        assertThat(retryRegistry.retry("notificationService").getRetryConfig().getMaxAttempts())
                .isEqualTo(1);
        assertThat(circuitBreaker.getCircuitBreakerConfig().getMinimumNumberOfCalls()).isEqualTo(5);
        assertThat(circuitBreaker.getCircuitBreakerConfig().getFailureRateThreshold()).isEqualTo(50f);
        assertThat(circuitBreaker.getState()).isEqualTo(CircuitBreaker.State.CLOSED);

        UUID taskId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        mockServer.expect(times(5), requestTo("http://localhost:8081/api/notifications/task-completed"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));

        for (int call = 1; call <= 5; call++) {
            assertThatThrownBy(() -> notificationClient.sendTaskCompleted(taskId, userId))
                    .isInstanceOf(HttpServerErrorException.ServiceUnavailable.class);
            assertThat(circuitBreaker.getState()).isEqualTo(
                    call < 5 ? CircuitBreaker.State.CLOSED : CircuitBreaker.State.OPEN);
        }

        assertThat(circuitBreaker.getMetrics().getNumberOfFailedCalls()).isEqualTo(5);
        assertThat(circuitBreaker.getMetrics().getFailureRate()).isEqualTo(100f);

        assertThatThrownBy(() -> notificationClient.sendTaskCompleted(taskId, userId))
                .isInstanceOf(CallNotPermittedException.class);
        mockServer.verify();
    }
}

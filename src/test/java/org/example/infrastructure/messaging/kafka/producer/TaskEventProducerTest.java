package org.example.infrastructure.messaging.kafka.producer;

import org.apache.kafka.clients.producer.RecordMetadata;
import org.example.application.event.TaskCompletedEvent;
import org.junit.jupiter.api.Test;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

class TaskEventProducerTest {
    @SuppressWarnings("unchecked")
    private final KafkaTemplate<String, TaskCompletedEvent> template = mock(KafkaTemplate.class);
    private final TaskEventProducer producer = new TaskEventProducer(template);
    private final TaskCompletedEvent event = new TaskCompletedEvent(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID());

    @Test
    @SuppressWarnings("unchecked")
    void shouldWaitForSendResult() throws Exception {
        CompletableFuture<SendResult<String, TaskCompletedEvent>> future = mock(CompletableFuture.class);
        SendResult<String, TaskCompletedEvent> result = mock(SendResult.class);
        RecordMetadata metadata = mock(RecordMetadata.class);
        when(template.send("task-events", event.taskId().toString(), event)).thenReturn(future);
        when(future.get(10, java.util.concurrent.TimeUnit.SECONDS)).thenReturn(result);
        when(result.getRecordMetadata()).thenReturn(metadata);
        when(metadata.topic()).thenReturn("task-events");
        when(metadata.partition()).thenReturn(2);
        when(metadata.offset()).thenReturn(42L);

        assertThatCode(() -> producer.publishAndWait(event)).doesNotThrowAnyException();

        verify(future).get(10, java.util.concurrent.TimeUnit.SECONDS);
        verify(metadata).topic();
        verify(metadata).partition();
        verify(metadata).offset();
    }

    @Test
    void shouldPropagateSendFailure() {
        RuntimeException failure = new RuntimeException("Broker unavailable");
        when(template.send("task-events", event.taskId().toString(), event))
                .thenReturn(CompletableFuture.failedFuture(failure));

        assertThatThrownBy(() -> producer.publishAndWait(event))
                .isInstanceOf(IllegalStateException.class)
                .hasCause(failure);
    }

    @Test
    @SuppressWarnings("unchecked")
    void shouldPropagateAcknowledgmentTimeout() throws Exception {
        CompletableFuture<SendResult<String, TaskCompletedEvent>> future = mock(CompletableFuture.class);
        when(template.send("task-events", event.taskId().toString(), event)).thenReturn(future);
        when(future.get(10, java.util.concurrent.TimeUnit.SECONDS))
                .thenThrow(new java.util.concurrent.TimeoutException("No acknowledgment"));

        assertThatThrownBy(() -> producer.publishAndWait(event))
                .isInstanceOf(IllegalStateException.class)
                .hasCauseInstanceOf(java.util.concurrent.TimeoutException.class);
    }

    @Test
    void shouldRestoreInterruptFlag() {
        when(template.send("task-events", event.taskId().toString(), event))
                .thenReturn(new CompletableFuture<>());
        try {
            Thread.currentThread().interrupt();

            assertThatThrownBy(() -> producer.publishAndWait(event))
                    .isInstanceOf(IllegalStateException.class)
                    .hasCauseInstanceOf(InterruptedException.class);
            assertThat(Thread.currentThread().isInterrupted()).isTrue();
        } finally {
            Thread.interrupted();
        }
    }
}

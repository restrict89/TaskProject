package org.example.infrastructure.messaging.kafka.producer;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.example.application.event.TaskCompletedEvent;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.stereotype.Service;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

@Service
@RequiredArgsConstructor
@Slf4j
public class TaskEventProducer {
    private static final  String TOPIC = "task-events";

    private final KafkaTemplate<String, TaskCompletedEvent> kafkaTemplate;

    public CompletableFuture<SendResult<String, TaskCompletedEvent>> publish(
            TaskCompletedEvent event
    ) {
        return kafkaTemplate.send(
                TOPIC,
                event.taskId().toString(),
                event
        );
    }

    public void publishAndWait(TaskCompletedEvent event) {
        CompletableFuture<SendResult<String, TaskCompletedEvent>> future = publish(event);
        try {
            SendResult<String, TaskCompletedEvent> result = future.get(10, TimeUnit.SECONDS);
            var metadata = result.getRecordMetadata();
            log.info("Task completed event sent: topic={}, partition={}, offset={}",
                    metadata.topic(), metadata.partition(), metadata.offset());
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while waiting for Kafka send", ex);
        } catch (ExecutionException ex ) {
            throw new IllegalStateException("Failed to publish task completed event", ex.getCause());
        } catch (TimeoutException ex) {
            throw new IllegalStateException(
                    "Timed out waiting for Kafka acknowledgment", ex);
        }

    }
}

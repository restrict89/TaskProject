package org.example.infrastructure.messaging.kafka.consumer;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.example.application.event.TaskCompletedEvent;
import org.example.application.event.TaskEventHandler;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class TaskEventConsumer {
    private final TaskEventHandler taskEventHandler;

    @KafkaListener(
            topics = "task-events",
            groupId = "task-notifications"
    )
    public void consume(
            TaskCompletedEvent event,
            @Header(KafkaHeaders.RECEIVED_TOPIC) String topic,
            @Header(KafkaHeaders.RECEIVED_PARTITION) int partition,
            @Header(KafkaHeaders.OFFSET) long offset
    ) {
        log.info("Task completed event received: topic={}, partition={}, offset={}",
                topic, partition, offset);
        taskEventHandler.handle(event);
    }
}

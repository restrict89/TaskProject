package org.example.infrastructure.messaging.kafka.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.common.TopicPartition;
import org.example.application.event.TaskCompletedEvent;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.ConsumerRecordRecoverer;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.FixedBackOff;

@Configuration
public class KafkaConfig {

    private static final String TOPIC_DLT = "task-events.DLT";

    @Bean
    public NewTopic taskEventsDltTopic() {
        return new NewTopic(TOPIC_DLT, 1, (short) 1);
    }

    @Bean
    public DefaultErrorHandler kafkaErrorHandler(
            KafkaTemplate<String, TaskCompletedEvent> kafkaTemplate
    ) {
        ConsumerRecordRecoverer dltRecoverer = new DeadLetterPublishingRecoverer(
                kafkaTemplate,
                (record, exception) ->
                        new TopicPartition(TOPIC_DLT, -1)
        );
        return new DefaultErrorHandler(
                dltRecoverer,
                new FixedBackOff(2000L, 3L)
        );
    }
}

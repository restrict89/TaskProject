package org.example.infrastructure.messaging.notification.config;

import org.example.infrastructure.messaging.externalclient.ExternalNotificationClient;
import org.example.infrastructure.messaging.notification.MetricsNotificationDecorator;
import org.example.infrastructure.messaging.notification.NotificationSender;
import org.example.infrastructure.messaging.notification.adapter.ExternalNotificationAdapter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

@Configuration
public class NotificationSenderConfig {

    @Bean
    public ExternalNotificationClient externalNotificationClient() {
        return new ExternalNotificationClient();
    }

    @Bean
    public ExternalNotificationAdapter externalNotificationAdapter(
            ExternalNotificationClient client
    ) {
        return new ExternalNotificationAdapter(client);
    }

    @Bean
    @Primary
    public NotificationSender metricsNotificationDecorator(
            ExternalNotificationAdapter adapter
    ) {
        return new MetricsNotificationDecorator(adapter);
    }
}

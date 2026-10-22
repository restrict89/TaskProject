package org.example.config;

import org.example.notification.EmailNotificationService;
import org.example.notification.NotificationService;
import org.example.notification.TelegramNotificationService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

@Configuration(proxyBeanMethods = false)
public class NotificationConfig {

    @Bean
    @Primary
    public NotificationService emailNotificationService() {
        return new EmailNotificationService();
    }

    @Bean
    public NotificationService telegramNotificationService() {
        return new TelegramNotificationService();
    }
}

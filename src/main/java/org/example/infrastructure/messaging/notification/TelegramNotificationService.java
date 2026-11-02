package org.example.infrastructure.messaging.notification;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;


import org.example.domain.Task;
import org.example.domain.User;

public class TelegramNotificationService implements NotificationService {
    private static final Logger log = LoggerFactory.getLogger(TelegramNotificationService.class);

    @Override
    public void send(User user) {
        send(user.getEmail(), "Notification");
    }

    @Override
    public void notifyTaskAssigned(Task task, User user) {
        send(user.getEmail(), "Task assigned: " + task.getTitle());
    }

    @Override
    public void notifyTaskCompleted(Task task, User user) {
        send(user.getEmail(), "Task completed: " + task.getTitle());
    }

    private void send(String telegram, String message) {
        log.info("Telegram to {}: {}", telegram, message);
    }
}

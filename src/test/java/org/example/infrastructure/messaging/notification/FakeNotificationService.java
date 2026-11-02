package org.example.infrastructure.messaging.notification;

import org.example.domain.Task;
import org.example.domain.User;

public class FakeNotificationService implements NotificationService {
    private Notification lastNotification;

    @Override
    public void send(User user) {
        lastNotification = new Notification("general", null, user);
    }

    @Override
    public void notifyTaskAssigned(Task task, User user) {
        lastNotification = new Notification("assigned", task, user);
    }

    @Override
    public void notifyTaskCompleted(Task task, User user) {
        lastNotification = new Notification("completed", task, user);
    }

    public Notification getLastNotification() {
        return lastNotification;
    }

    public record Notification(String type, Task task, User user) {
    }
}

package org.example.infrastructure.messaging.notification;

import org.example.domain.Task;
import org.example.domain.User;

public interface NotificationService {
    void send(User user);

    void notifyTaskAssigned(Task task, User user);

    void notifyTaskCompleted(Task task, User user);
}

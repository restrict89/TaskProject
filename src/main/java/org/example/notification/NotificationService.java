package org.example.notification;

import org.example.domain.Task;
import org.example.domain.User;

public interface NotificationService {
    void notifyTaskAssigned(Task task, User user);

    void notifyTaskCompleted(Task task, User user);
}

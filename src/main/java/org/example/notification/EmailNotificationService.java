package org.example.notification;

import org.example.domain.Task;
import org.example.domain.User;
import org.springframework.stereotype.Service;

@Service
public class EmailNotificationService implements NotificationService {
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

    private void send(String email, String message) {
        System.out.println("Email to " + email + ": " + message);
    }
}

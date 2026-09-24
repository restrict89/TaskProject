package org.example.application;

import org.example.domain.Task;
import org.example.domain.User;
import org.example.notification.NotificationService;

import java.util.Objects;

public class TaskService {
    private final NotificationService notificationService;

    public TaskService(NotificationService notificationService) {
        this.notificationService = Objects.requireNonNull(notificationService, "notificationService");
    }

    public void assign(Task task, User user) {
        Task requiredTask = Objects.requireNonNull(task, "task");
        User requiredUser = Objects.requireNonNull(user, "user");

        requiredTask.assignTo(requiredUser);
        notificationService.notifyTaskAssigned(requiredTask, requiredUser);
    }

    public void start(Task task) {
        Objects.requireNonNull(task, "task").startProgress();
    }

    public void complete(Task task) {
        Task requiredTask = Objects.requireNonNull(task, "task");

        requiredTask.complete();
        if (requiredTask.getAssignee() != null) {
            notificationService.notifyTaskCompleted(requiredTask, requiredTask.getAssignee());
        }
    }
}

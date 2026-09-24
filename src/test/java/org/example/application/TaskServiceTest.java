package org.example.application;

import org.example.domain.Project;
import org.example.domain.Task;
import org.example.domain.TaskStatus;
import org.example.domain.User;
import org.example.notification.FakeNotificationService;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;

class TaskServiceTest {
    @Test
    void assignsTaskAndSendsNotification() {
        FakeNotificationService notifications = new FakeNotificationService();
        TaskService taskService = new TaskService(notifications);
        User user = new User("Alice", "alice@example.com");
        Task task = createTask(user);

        taskService.assign(task, user);

        assertSame(user, task.getAssignee());
        assertNotNull(notifications.getLastNotification());
        assertEquals("assigned", notifications.getLastNotification().type());
        assertSame(task, notifications.getLastNotification().task());
        assertSame(user, notifications.getLastNotification().user());
    }

    @Test
    void startsAndCompletesTaskAndNotifiesAssignee() {
        FakeNotificationService notifications = new FakeNotificationService();
        TaskService taskService = new TaskService(notifications);
        User user = new User("Alice", "alice@example.com");
        Task task = createTask(user);

        taskService.assign(task, user);
        taskService.start(task);
        taskService.complete(task);

        assertEquals(TaskStatus.DONE, task.getStatus());
        assertEquals("completed", notifications.getLastNotification().type());
        assertSame(task, notifications.getLastNotification().task());
        assertSame(user, notifications.getLastNotification().user());
    }

    @Test
    void completeWithoutAssigneeDoesNotSendCompletionNotification() {
        FakeNotificationService notifications = new FakeNotificationService();
        TaskService taskService = new TaskService(notifications);
        User user = new User("Alice", "alice@example.com");
        Task task = createTask(user);

        taskService.start(task);
        taskService.complete(task);

        assertEquals(TaskStatus.DONE, task.getStatus());
        assertFalse(hasNotification(notifications));
    }

    private static Task createTask(User owner) {
        Project project = owner.createProject("Task tracker");
        return project.addTask("Create service layer", "Add task operations");
    }

    private static boolean hasNotification(FakeNotificationService notifications) {
        return notifications.getLastNotification() != null;
    }
}

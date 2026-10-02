package org.example.application;

import org.example.domain.Project;
import org.example.domain.Task;
import org.example.domain.TaskStatus;
import org.example.domain.User;
import org.example.notification.FakeNotificationService;
import org.example.repository.TaskRepository;
import org.example.repository.UserRepository;
import org.junit.jupiter.api.Test;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

class TaskServiceTest {
    @Test
    void assignsTaskAndSendsNotification() {
        FakeNotificationService notifications = new FakeNotificationService();
        User user = new User("Alice", "alice@example.com");
        Task task = createTask(user);
        TaskService taskService = taskService(task, user, notifications);

        taskService.assign(task.getId(), user.getId());

        assertSame(user, task.getAssignee());
        assertNotNull(notifications.getLastNotification());
        assertEquals("assigned", notifications.getLastNotification().type());
        assertSame(task, notifications.getLastNotification().task());
        assertSame(user, notifications.getLastNotification().user());
    }

    @Test
    void startsAndCompletesTaskAndNotifiesAssignee() {
        FakeNotificationService notifications = new FakeNotificationService();
        User user = new User("Alice", "alice@example.com");
        Task task = createTask(user);
        TaskService taskService = taskService(task, user, notifications);

        taskService.assign(task.getId(), user.getId());
        taskService.start(task.getId());
        taskService.complete(task.getId());

        assertEquals(TaskStatus.DONE, task.getStatus());
        assertEquals("completed", notifications.getLastNotification().type());
        assertSame(task, notifications.getLastNotification().task());
        assertSame(user, notifications.getLastNotification().user());
    }

    @Test
    void completeWithoutAssigneeDoesNotSendCompletionNotification() {
        FakeNotificationService notifications = new FakeNotificationService();
        User user = new User("Alice", "alice@example.com");
        Task task = createTask(user);
        TaskService taskService = taskService(task, user, notifications);

        taskService.start(task.getId());
        taskService.complete(task.getId());

        assertEquals(TaskStatus.DONE, task.getStatus());
        assertNull(notifications.getLastNotification());
    }

    private static Task createTask(User owner) {
        Project project = owner.createProject("Task tracker");
        return project.addTask("Create service layer", "Add task operations");
    }

    private static TaskService taskService(
            Task task,
            User user,
            FakeNotificationService notifications
    ) {
        return new TaskService(
                taskRepository(task),
                userRepository(user),
                notifications
        );
    }

    private static TaskRepository taskRepository(Task task) {
        return repositoryProxy(TaskRepository.class, invocation -> {
            if (invocation.method().getName().equals("findById")) {
                UUID taskId = (UUID) invocation.arguments()[0];
                return task.getId().equals(taskId)
                        ? Optional.of(task)
                        : Optional.empty();
            }
            if (invocation.method().getName().equals("save")) {
                throw new AssertionError("TaskService must not call save()");
            }
            throw new UnsupportedOperationException(invocation.method().getName());
        });
    }

    private static UserRepository userRepository(User user) {
        return repositoryProxy(UserRepository.class, invocation -> {
            if (invocation.method().getName().equals("findById")) {
                UUID userId = (UUID) invocation.arguments()[0];
                return user.getId().equals(userId)
                        ? Optional.of(user)
                        : Optional.empty();
            }
            throw new UnsupportedOperationException(invocation.method().getName());
        });
    }

    private static <T> T repositoryProxy(
            Class<T> repositoryType,
            RepositoryInvocationHandler handler
    ) {
        InvocationHandler invocationHandler = (proxy, method, arguments) -> {
            if (method.getDeclaringClass() == Object.class) {
                return method.invoke(handler, arguments);
            }
            return handler.invoke(new RepositoryInvocation(method, arguments));
        };

        return repositoryType.cast(Proxy.newProxyInstance(
                repositoryType.getClassLoader(),
                new Class<?>[]{repositoryType},
                invocationHandler
        ));
    }

    @FunctionalInterface
    private interface RepositoryInvocationHandler {
        Object invoke(RepositoryInvocation invocation) throws Throwable;
    }

    private record RepositoryInvocation(
            java.lang.reflect.Method method,
            Object[] arguments
    ) {
    }
}

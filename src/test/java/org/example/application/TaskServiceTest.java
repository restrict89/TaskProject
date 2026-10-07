package org.example.application;

import org.example.application.event.TaskAssignedEvent;
import org.example.application.event.TaskCompletedEvent;
import org.example.domain.Project;
import org.example.domain.Task;
import org.example.domain.TaskStatus;
import org.example.domain.User;
import org.example.repository.TaskRepository;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;

import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static org.example.testsupport.RepositoryTestSupport.repositoryProxy;
import static org.example.testsupport.RepositoryTestSupport.userRepository;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

class TaskServiceTest {
    @Test
    void assignsTaskAndPublishesEvent() {
        AtomicReference<Object> publishedEvent = new AtomicReference<>();
        User user = new User("Alice", "alice@example.com");
        Task task = createTask(user);
        TaskService taskService = taskService(task, user, publishedEvent::set);

        taskService.assign(task.getId(), user.getId());

        assertSame(user, task.getAssignee());

        TaskAssignedEvent event = assertInstanceOf(
                TaskAssignedEvent.class,
                publishedEvent.get()
        );
        assertEquals(task.getId(), event.taskId());
        assertEquals(user.getId(), event.assigneeId());
    }

    @Test
    void startsAndCompletesTask() {
        AtomicReference<Object> publishedEvent = new AtomicReference<>();
        User user = new User("Alice", "alice@example.com");
        Task task = createTask(user);
        TaskService taskService = taskService(task, user, publishedEvent::set);

        taskService.assign(task.getId(), user.getId());
        taskService.start(task.getId());
        taskService.complete(task.getId());

        assertEquals(TaskStatus.DONE, task.getStatus());

        TaskCompletedEvent event = assertInstanceOf(
                TaskCompletedEvent.class,
                publishedEvent.get()
        );
        assertEquals(task.getId(), event.taskId());
        assertEquals(user.getId(), event.assigneeId());
    }

    @Test
    void completesTaskWithoutAssignee() {
        AtomicReference<Object> publishedEvent = new AtomicReference<>();
        User user = new User("Alice", "alice@example.com");
        Task task = createTask(user);
        TaskService taskService = taskService(task, user, publishedEvent::set);

        taskService.start(task.getId());
        taskService.complete(task.getId());

        assertEquals(TaskStatus.DONE, task.getStatus());
        assertNull(publishedEvent.get());
    }

    private static Task createTask(User owner) {
        Project project = owner.createProject("Task tracker");
        return project.addTask("Create service layer", "Add task operations");
    }

    private static TaskService taskService(
            Task task,
            User user,
            ApplicationEventPublisher eventPublisher
    ) {
        return new TaskService(
                taskRepository(task),
                userRepository(user),
                eventPublisher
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
}

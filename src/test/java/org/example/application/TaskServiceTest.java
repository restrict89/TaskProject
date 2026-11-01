package org.example.application;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.example.helper.JsonHelper;
import org.example.domain.OutboxEvent;
import org.example.domain.Project;
import org.example.domain.Task;
import org.example.domain.TaskStatus;
import org.example.domain.User;
import org.example.dto.response.TaskResponse;
import org.example.repository.OutboxEventRepository;
import org.example.repository.ProjectRepository;
import org.example.repository.IdempotencyRecordRepository;
import org.example.repository.TaskRepository;
import org.example.mapper.TaskMapper;
import org.mapstruct.factory.Mappers;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static org.example.testsupport.RepositoryTestSupport.repositoryProxy;
import static org.example.testsupport.RepositoryTestSupport.userRepository;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.mock;

class TaskServiceTest {
    private static final TaskMapper TASK_MAPPER = Mappers.getMapper(TaskMapper.class);

    @Test
    void getsTaskById() {
        AtomicReference<OutboxEvent> savedOutboxEvent = new AtomicReference<>();
        User user = new User("Alice", "alice@example.com");
        Task task = createTask(user);
        task.assignTo(user);
        task.startProgress();
        TaskService taskService = taskService(task, user, savedOutboxEvent);

        TaskResponse response = taskService.getTask(task.getId());

        assertEquals(task.getId(), response.id());
        assertEquals(task.getTitle(), response.title());
        assertEquals(task.getDescription(), response.description());
        assertEquals(TaskStatus.IN_PROGRESS, response.status());
        assertEquals(task.getProject().getId(), response.projectId());
        assertEquals(user.getId(), response.assigneeId());
    }

    @Test
    void assignsTaskAndSavesOutboxEvent() {
        AtomicReference<OutboxEvent> savedOutboxEvent = new AtomicReference<>();
        User user = new User("Alice", "alice@example.com");
        Task task = createTask(user);
        TaskService taskService = taskService(task, user, savedOutboxEvent);

        taskService.assign(task.getId(), user.getId());

        assertSame(user, task.getAssignee());

        OutboxEvent event = savedOutboxEvent.get();
        assertEquals("TASK_ASSIGNED", event.getEventType());
        org.example.application.event.TaskAssignedEvent payload = org.example.testsupport.JsonTestHelper
                .readPayload(event.getPayload(), org.example.application.event.TaskAssignedEvent.class);
        assertEquals(task.getId(), payload.taskId());
        assertEquals(user.getId(), payload.assigneeId());
        org.junit.jupiter.api.Assertions.assertNotNull(payload.occurredAt());
    }

    @Test
    void startsAndCompletesTask() {
        AtomicReference<OutboxEvent> savedOutboxEvent = new AtomicReference<>();
        User user = new User("Alice", "alice@example.com");
        Task task = createTask(user);
        TaskService taskService = taskService(task, user, savedOutboxEvent);

        taskService.assign(task.getId(), user.getId());
        taskService.start(task.getId());
        taskService.complete(task.getId());

        assertEquals(TaskStatus.DONE, task.getStatus());

        assertEquals("TASK_COMPLETED", savedOutboxEvent.get().getEventType());
    }

    @Test
    void completesTaskWithoutAssignee() {
        AtomicReference<OutboxEvent> savedOutboxEvent = new AtomicReference<>();
        User user = new User("Alice", "alice@example.com");
        Task task = createTask(user);
        TaskService taskService = taskService(task, user, savedOutboxEvent);

        taskService.start(task.getId());
        taskService.complete(task.getId());

        assertEquals(TaskStatus.DONE, task.getStatus());
        assertNull(savedOutboxEvent.get());
    }

    private static Task createTask(User owner) {
        Project project = owner.createProject("Task tracker");
        return project.addTask("Create service layer", "Add task operations");
    }

    private static TaskService taskService(
            Task task,
            User user,
            AtomicReference<OutboxEvent> savedOutboxEvent
    ) {
        return new TaskService(
                taskRepository(task),
                userRepository(user),
                outboxEventRepository(savedOutboxEvent),
                mock(ProjectRepository.class),
                mock(IdempotencyRecordRepository.class),
                new JsonHelper(new ObjectMapper().findAndRegisterModules()),
                TASK_MAPPER
        );
    }

    private static TaskRepository taskRepository(Task task) {
        return repositoryProxy(TaskRepository.class, invocation -> {
            if (invocation.method().getName().equals("findByIdWithProjectAndAssignee")) {
                UUID taskId = (UUID) invocation.arguments()[0];
                return task.getId().equals(taskId)
                        ? Optional.of(task)
                        : Optional.empty();
            }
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

    private static OutboxEventRepository outboxEventRepository(
            AtomicReference<OutboxEvent> savedOutboxEvent
    ) {
        return repositoryProxy(OutboxEventRepository.class, invocation -> {
            if (invocation.method().getName().equals("save")) {
                OutboxEvent event = (OutboxEvent) invocation.arguments()[0];
                savedOutboxEvent.set(event);
                return event;
            }
            throw new UnsupportedOperationException(invocation.method().getName());
        });
    }
}

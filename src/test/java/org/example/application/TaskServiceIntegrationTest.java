package org.example.application;

import jakarta.persistence.EntityManager;
import org.example.application.event.TaskAssignedEvent;
import org.example.application.event.TaskCompletedEvent;
import org.example.domain.Project;
import org.example.domain.Task;
import org.example.domain.TaskStatus;
import org.example.domain.User;
import org.example.notification.NotificationService;
import org.example.repository.ProjectRepository;
import org.example.repository.TaskRepository;
import org.example.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.event.EventListener;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.UUID;

import static org.example.testsupport.JpaTestSupport.flushAndClear;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;

@SpringBootTest
@Testcontainers
public class TaskServiceIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres =
            new PostgreSQLContainer<>("postgres:17-alpine");

    @Autowired
    private ProjectService projectService;

    @Autowired
    private TaskService taskService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @MockitoBean
    private TaskAssignedEventHandler taskAssignedEventHandler;

    @MockitoBean
    private TaskCompletedEventHandler taskCompletedEventHandler;

    @MockitoBean
    private NotificationService notificationService;

    @Test
    @Transactional
    void shouldStartTaskUsingDirtyChecking() {
        User owner = new User("Anna", "anna@example.com");
        userRepository.save(owner);

        Project project = owner.createProject("Backend");
        projectRepository.save(project);

        UUID projectId = project.getId();
        UUID taskId = projectService.addTask(projectId, "Implement login", "Add authentication");

        flushAndClear(entityManager);

        taskService.start(taskId);

        flushAndClear(entityManager);

        Task foundTask = taskRepository.findById(taskId)
                .orElseThrow();

        assertEquals(TaskStatus.IN_PROGRESS, foundTask.getStatus());
    }

    @Test
    @Transactional
    void shouldCompleteTaskUsingDirtyChecking() {
        User owner = new User("Anna", "anna@example.com");
        userRepository.save(owner);

        Project project = owner.createProject("Backend");
        projectRepository.save(project);

        UUID projectId = project.getId();
        UUID taskId = projectService.addTask(projectId, "Implement login", "Add authentication");

        flushAndClear(entityManager);

        taskService.start(taskId);

        flushAndClear(entityManager);

        taskService.complete(taskId);

        flushAndClear(entityManager);

        Task foundTask = taskRepository.findById(taskId)
                .orElseThrow();

        assertEquals(TaskStatus.DONE, foundTask.getStatus());
    }

    @Test
    @Transactional
    void shouldPublishTaskAssignedEventWhenTaskAssigned() {
        User owner = new User("Anna", "anna@example.com");
        userRepository.save(owner);

        User assignee = new User("Kate", "kate@example.com");
        userRepository.save(assignee);

        Project project = owner.createProject("Backend");
        projectRepository.save(project);

        UUID taskId = projectService.addTask(
                project.getId(),
                "Implement login",
                "Add authentication"
        );

        flushAndClear(entityManager);

        ArgumentCaptor<TaskAssignedEvent> eventCaptor =
                ArgumentCaptor.forClass(TaskAssignedEvent.class);

        taskService.assign(taskId, assignee.getId());

        verify(taskAssignedEventHandler).handle(eventCaptor.capture());

        TaskAssignedEvent event = eventCaptor.getValue();

        assertEquals(taskId, event.taskId());
        assertEquals(assignee.getId(), event.assigneeId());
    }

    @Test
    @Transactional
    void shouldPublishTaskCompletedEventWhenTaskCompleted() {
        User owner = new User("Anna", "anna@example.com");
        userRepository.save(owner);

        User assignee = new User("Kate", "kate@example.com");
        userRepository.save(assignee);

        Project project = owner.createProject("Backend");
        projectRepository.save(project);

        UUID taskId = projectService.addTask(
                project.getId(),
                "Implement login",
                "Add authentication"
        );

        flushAndClear(entityManager);

        taskService.assign(taskId, assignee.getId());
        taskService.start(taskId);

        ArgumentCaptor<TaskCompletedEvent> eventCaptor =
                ArgumentCaptor.forClass(TaskCompletedEvent.class);

        taskService.complete(taskId);

        verify(taskCompletedEventHandler).handle(eventCaptor.capture());

        TaskCompletedEvent event = eventCaptor.getValue();

        assertEquals(taskId, event.taskId());
        assertEquals(assignee.getId(), event.assigneeId());
    }

    @Test
    @Transactional
    void shouldCompleteUnassignedTaskWithoutPublishingCompletedEvent() {
        User owner = new User("Anna", "anna@example.com");
        userRepository.save(owner);

        Project project = owner.createProject("Backend");
        projectRepository.save(project);

        UUID taskId = projectService.addTask(
                project.getId(),
                "Implement login",
                "Add authentication"
        );

        flushAndClear(entityManager);

        taskService.start(taskId);
        taskService.complete(taskId);

        flushAndClear(entityManager);

        Task foundTask = taskRepository.findById(taskId)
                .orElseThrow();

        assertEquals(TaskStatus.DONE, foundTask.getStatus());

        verify(taskCompletedEventHandler, never())
                .handle(any(TaskCompletedEvent.class));
    }

    @Test
    void shouldNotifyAssigneeWhenTaskCompleted() {
        CompletedTaskIds ids = transactionTemplate.execute(status -> {
            User owner = new User("Complete Owner", "complete-owner@example.com");
            userRepository.save(owner);

            User assignee = new User("Complete Assignee", "complete-assignee@example.com");
            userRepository.save(assignee);

            Project project = owner.createProject("Backend");
            Task task = project.addTask("Implement login", "Add authentication");
            task.assignTo(assignee);
            task.startProgress();
            projectRepository.save(project);

            return new CompletedTaskIds(task.getId(), assignee.getId());
        });

        reset(notificationService);

        transactionTemplate.executeWithoutResult(status -> taskService.complete(ids.taskId()));

        ArgumentCaptor<Task> taskCaptor = ArgumentCaptor.forClass(Task.class);
        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);

        verify(notificationService)
                .notifyTaskCompleted(taskCaptor.capture(), userCaptor.capture());

        assertEquals(ids.taskId(), taskCaptor.getValue().getId());
        assertEquals(TaskStatus.DONE, taskCaptor.getValue().getStatus());
        assertEquals(ids.assigneeId(), userCaptor.getValue().getId());
    }

    @Test
    @Transactional
    void shouldNotCompleteTodoTask() {
        User owner = new User("Anna", "anna@example.com");
        userRepository.save(owner);

        Project project = owner.createProject("Backend");
        projectRepository.save(project);

        UUID taskId = projectService.addTask(
                project.getId(),
                "Implement login",
                "Add authentication"
        );

        flushAndClear(entityManager);

        assertThrows(
                IllegalStateException.class,
                () -> taskService.complete(taskId)
        );

        flushAndClear(entityManager);

        Task foundTask = taskRepository.findById(taskId)
                .orElseThrow();

        assertEquals(TaskStatus.TODO, foundTask.getStatus());
    }

    @Test
    void shouldKeepAssignmentWhenNotificationFailsAfterCommit() {
        AssignmentIds ids = transactionTemplate.execute(status -> {
            User owner = new User("Keep Assignment Owner", "keep-assignment-owner@example.com");
            userRepository.save(owner);

            User assignee = new User("Keep Assignment Assignee", "keep-assignment-assignee@example.com");
            userRepository.save(assignee);

            Project project = owner.createProject("Backend");
            projectRepository.save(project);

            UUID taskId = projectService.addTask(
                    project.getId(),
                    "Implement login",
                    "Add authentication"
            );

            return new AssignmentIds(taskId, assignee.getId());
        });

        doThrow(new RuntimeException("Notification failed"))
                .when(notificationService)
                .notifyTaskAssigned(any(Task.class), any(User.class));

        transactionTemplate.executeWithoutResult(status ->
                taskService.assign(ids.taskId(), ids.assigneeId())
        );

        Task foundTask = transactionTemplate.execute(status -> taskRepository.findById(ids.taskId())
                .orElseThrow());

        assertEquals(ids.assigneeId(), foundTask.getAssignee().getId());
    }

    @Test
    void shouldNotNotifyWhenAssignmentTransactionRollsBack() {
        AssignmentIds ids = transactionTemplate.execute(status -> {
            User owner = new User("Rollback Transaction Owner", "rollback-transaction-owner@example.com");
            userRepository.save(owner);

            User assignee = new User("Rollback Transaction Assignee", "rollback-transaction-assignee@example.com");
            userRepository.save(assignee);

            Project project = owner.createProject("Backend");
            projectRepository.save(project);

            UUID taskId = projectService.addTask(
                    project.getId(),
                    "Implement login",
                    "Add authentication"
            );

            return new AssignmentIds(taskId, assignee.getId());
        });

        reset(notificationService);

        transactionTemplate.executeWithoutResult(status -> {
            taskService.assign(ids.taskId(), ids.assigneeId());
            status.setRollbackOnly();
        });

        verify(notificationService, never())
                .notifyTaskAssigned(any(Task.class), any(User.class));

        Task foundTask = transactionTemplate.execute(status -> taskRepository.findById(ids.taskId())
                .orElseThrow());

        assertNull(foundTask.getAssignee());
    }

    private record AssignmentIds(UUID taskId, UUID assigneeId) {
    }

    private record CompletedTaskIds(UUID taskId, UUID assigneeId) {
    }

    interface TaskAssignedEventHandler {
        void handle(TaskAssignedEvent event);
    }

    interface TaskCompletedEventHandler {
        void handle(TaskCompletedEvent event);
    }

    @TestConfiguration
    static class TaskEventTestConfiguration {
        @Bean
        TaskAssignedEventListener taskAssignedEventListener(
                TaskAssignedEventHandler handler
        ) {
            return new TaskAssignedEventListener(handler);
        }

        @Bean
        TaskCompletedEventListener taskCompletedEventListener(
                TaskCompletedEventHandler handler
        ) {
            return new TaskCompletedEventListener(handler);
        }
    }

    static class TaskAssignedEventListener {
        private final TaskAssignedEventHandler handler;

        TaskAssignedEventListener(TaskAssignedEventHandler handler) {
            this.handler = handler;
        }

        @EventListener
        void onTaskAssigned(TaskAssignedEvent event) {
            handler.handle(event);
        }
    }

    static class TaskCompletedEventListener {
        private final TaskCompletedEventHandler handler;

        TaskCompletedEventListener(TaskCompletedEventHandler handler) {
            this.handler = handler;
        }

        @EventListener
        void onTaskCompleted(TaskCompletedEvent event) {
            handler.handle(event);
        }
    }
}

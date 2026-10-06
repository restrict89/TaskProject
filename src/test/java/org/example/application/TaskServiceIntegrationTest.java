package org.example.application;

import jakarta.persistence.EntityManager;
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
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.UUID;

import static org.example.testsupport.JpaTestSupport.flushAndClear;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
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
    void shouldNotifyAssigneeWhenTaskCompleted() {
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
        taskService.complete(taskId);

        ArgumentCaptor<Task> taskCaptor =
                ArgumentCaptor.forClass(Task.class);

        verify(notificationService)
                .notifyTaskCompleted(taskCaptor.capture(), eq(assignee));

        Task notifiedTask = taskCaptor.getValue();

        assertEquals(taskId, notifiedTask.getId());
        assertEquals(TaskStatus.DONE, notifiedTask.getStatus());
    }

    @Test
    @Transactional
    void shouldCompleteUnassignedTaskWithoutNotification() {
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

        verify(notificationService, never())
                .notifyTaskCompleted(any(Task.class), any(User.class));
    }
}

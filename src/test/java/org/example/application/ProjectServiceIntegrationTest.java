package org.example.application;

import static org.example.testsupport.UserTestSupport.testUser;

import jakarta.persistence.EntityManager;
import org.example.domain.Project;
import org.example.domain.Task;
import org.example.domain.TaskStatus;
import org.example.domain.TaskPriority;
import org.example.domain.User;
import org.example.dto.request.CreateTaskRequest;
import org.example.dto.response.TaskResponse;
import org.example.exception.ProjectNotFoundException;
import org.example.repository.ProjectRepository;
import org.example.repository.TaskRepository;
import org.example.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.example.testsupport.TestRsaKeyConfig;
import org.springframework.context.annotation.Import;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.List;
import java.util.UUID;

import static org.example.testsupport.JpaTestSupport.flushAndClear;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@Import(TestRsaKeyConfig.class)
@Testcontainers
public class ProjectServiceIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres =
            new PostgreSQLContainer<>("postgres:17-alpine");

    @Autowired
    private ProjectService projectService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private EntityManager entityManager;

    @Test
    @Transactional
    void shouldAddTaskToExistingProject() {
        User owner = testUser("Anna", "anna@example.com");
        userRepository.save(owner);

        Project project = owner.createProject("Backend");
        projectRepository.save(project);

        UUID projectId = project.getId();
        UUID taskId = projectService.addTask(projectId, "Implement login", "Add authentication");

        flushAndClear(entityManager);

        Task foundTask = taskRepository.findById(taskId)
                .orElseThrow();

        assertEquals("Implement login", foundTask.getTitle());
        assertEquals("Add authentication", foundTask.getDescription());
        assertEquals(TaskStatus.TODO, foundTask.getStatus());
        assertEquals(projectId, foundTask.getProject().getId());

    }

    @Test
    @Transactional
    void shouldCreateTaskAndReturnTaskResponse() {
        User owner = testUser("Anna", "anna@example.com");
        userRepository.save(owner);

        Project project = owner.createProject("Backend");
        projectRepository.save(project);

        UUID projectId = project.getId();

        TaskResponse response = projectService.createTask(
                projectId,
                new CreateTaskRequest(
                        "Implement REST API",
                        "Add task endpoints",
                        TaskPriority.MEDIUM
                )
        );

        flushAndClear(entityManager);

        Task foundTask = taskRepository.findById(response.id())
                .orElseThrow();

        assertEquals("Implement REST API", response.title());
        assertEquals("Add task endpoints", response.description());
        assertEquals(TaskStatus.TODO, response.status());
        assertEquals(projectId, response.projectId());
        assertNull(response.assigneeId());

        assertEquals("Implement REST API", foundTask.getTitle());
        assertEquals("Add task endpoints", foundTask.getDescription());
        assertEquals(TaskStatus.TODO, foundTask.getStatus());
        assertEquals(projectId, foundTask.getProject().getId());
    }

    @Test
    @Transactional
    void shouldReturnProjectTasks() {
        User owner = testUser("Anna", "anna@example.com");
        userRepository.save(owner);

        User assignee = testUser("Kate", "kate@example.com");
        userRepository.save(assignee);

        Project project = owner.createProject("Backend");
        Task secondTask = project.addTask("Second task", "Second description");
        Task firstTask = project.addTask("First task", "First description");
        firstTask.assignTo(assignee);
        projectRepository.save(project);

        UUID projectId = project.getId();

        flushAndClear(entityManager);

        List<TaskResponse> responses = projectService.getProjectTasks(projectId);

        assertEquals(2, responses.size());
        assertEquals(firstTask.getId(), responses.get(0).id());
        assertEquals("First task", responses.get(0).title());
        assertEquals("First description", responses.get(0).description());
        assertEquals(TaskStatus.TODO, responses.get(0).status());
        assertEquals(projectId, responses.get(0).projectId());
        assertEquals(assignee.getId(), responses.get(0).assigneeId());

        assertEquals(secondTask.getId(), responses.get(1).id());
        assertEquals("Second task", responses.get(1).title());
        assertEquals("Second description", responses.get(1).description());
        assertEquals(TaskStatus.TODO, responses.get(1).status());
        assertEquals(projectId, responses.get(1).projectId());
        assertNull(responses.get(1).assigneeId());
    }

    @Test
    @Transactional
    void shouldReturnEmptyListWhenProjectHasNoTasks() {
        User owner = testUser("Anna", "anna@example.com");
        userRepository.save(owner);

        Project project = owner.createProject("Backend");
        projectRepository.save(project);

        UUID projectId = project.getId();

        flushAndClear(entityManager);

        List<TaskResponse> responses = projectService.getProjectTasks(projectId);

        assertTrue(responses.isEmpty());
    }

    @Test
    @Transactional
    void shouldThrowProjectNotFoundWhenGettingTasksForMissingProject() {
        UUID projectId = UUID.randomUUID();

        ProjectNotFoundException exception = assertThrows(
                ProjectNotFoundException.class,
                () -> projectService.getProjectTasks(projectId)
        );

        assertEquals("Project not found: " + projectId, exception.getMessage());
    }

    @Test
    @Transactional
    void shouldRemoveTaskThroughOrphanRemoval() {
        User owner = testUser("Anna", "anna@example.com");
        userRepository.save(owner);

        Project project = owner.createProject("Backend");
        projectRepository.save(project);

        UUID projectId = project.getId();

        UUID taskId = projectService.addTask(
                projectId,
                "Implement login",
                "Add authentication"
        );

        flushAndClear(entityManager);

        projectService.removeTask(projectId, taskId);

        flushAndClear(entityManager);

        assertFalse(taskRepository.findById(taskId).isPresent());

    }
}

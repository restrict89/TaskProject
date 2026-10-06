package org.example.application;

import jakarta.persistence.EntityManager;
import org.example.domain.Project;
import org.example.domain.Task;
import org.example.domain.TaskStatus;
import org.example.domain.User;
import org.example.repository.ProjectRepository;
import org.example.repository.TaskRepository;
import org.example.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.UUID;

import static org.example.testsupport.JpaTestSupport.flushAndClear;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

@SpringBootTest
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
        User owner = new User("Anna", "anna@example.com");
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
    void shouldRemoveTaskThroughOrphanRemoval() {
        User owner = new User("Anna", "anna@example.com");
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

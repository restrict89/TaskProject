package org.example.repository;

import static org.example.testsupport.UserTestSupport.testUser;

import jakarta.persistence.EntityManager;
import org.example.domain.Project;
import org.example.domain.Task;
import org.example.domain.TaskStatus;
import org.example.domain.User;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import static org.example.testsupport.JpaTestSupport.flushAndClear;
import static org.junit.jupiter.api.Assertions.assertEquals;

@DataJpaTest
@Testcontainers
class ProjectRepositoryTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres =
            new PostgreSQLContainer<>("postgres:17-alpine");

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private EntityManager entityManager;

    @Test
    void shouldPersistTaskThroughProjectCascade() {
        User owner = testUser("Anna", "anna@example.com");
        userRepository.save(owner);

        Project project = owner.createProject("Backend");

        Task task = project.addTask(
                "Implement login",
                "Add authentication"
        );

        projectRepository.save(project);

        flushAndClear(entityManager);

        Task foundTask = taskRepository.findById(task.getId())
                .orElseThrow();

        assertEquals("Implement login", foundTask.getTitle());
        assertEquals(TaskStatus.TODO, foundTask.getStatus());
    }
}

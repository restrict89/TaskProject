package org.example.controller;

import static org.example.testsupport.UserTestSupport.testUser;

import com.fasterxml.jackson.databind.JsonNode;
import org.example.domain.Project;
import org.example.domain.Task;
import org.example.domain.TaskStatus;
import org.example.domain.User;
import org.example.repository.OutboxEventRepository;
import org.example.repository.ProjectRepository;
import org.example.repository.TaskRepository;
import org.example.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.example.application.JwtService;
import static org.example.testsupport.JwtTestSupport.bearerToken;
import org.example.testsupport.TestRsaKeyConfig;
import org.springframework.context.annotation.Import;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.UUID;

import static org.example.testsupport.JsonTestHelper.parseJson;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "outbox.scheduler.enabled=false"
)
@Import(TestRsaKeyConfig.class)
@Testcontainers
class TaskControllerIntegrationTest {
    private static final String GET_TASK_PATH = "/api/tasks/";

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres =
            new PostgreSQLContainer<>("postgres:17-alpine");

    private final HttpClient httpClient = HttpClient.newHttpClient();

    @Autowired
    private JwtService jwtService;

    @LocalServerPort
    private int port;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private OutboxEventRepository outboxEventRepository;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @BeforeEach
    void cleanDatabase() {
        transactionTemplate.executeWithoutResult(status -> {
            outboxEventRepository.deleteAllInBatch();
            taskRepository.deleteAllInBatch();
            projectRepository.deleteAllInBatch();
            userRepository.deleteAllInBatch();
        });
    }

    @Test
    void shouldReturnTaskById() throws Exception {
        TaskIds ids = transactionTemplate.execute(status -> {
            User owner = testUser("Anna", "anna@example.com");
            userRepository.save(owner);

            Project project = owner.createProject("Backend");
            Task task = project.addTask("Implement REST API", "Add task endpoints");
            task.startProgress();
            projectRepository.save(project);

            return new TaskIds(task.getId(), project.getId());
        });

        HttpResponse<String> response = getTask(ids.taskId());
        JsonNode body = parseJson(response.body());

        assertEquals(200, response.statusCode());
        assertEquals(ids.taskId().toString(), body.get("id").asText());
        assertEquals("Implement REST API", body.get("title").asText());
        assertEquals("Add task endpoints", body.get("description").asText());
        assertEquals("IN_PROGRESS", body.get("status").asText());
        assertEquals(ids.projectId().toString(), body.get("projectId").asText());
        assertTrue(body.get("assigneeId").isNull());
    }

    @Test
    void shouldReturnTaskWithAssignee() throws Exception {
        AssignedTaskIds ids = transactionTemplate.execute(status -> {
            User owner = testUser("Anna", "anna@example.com");
            userRepository.save(owner);

            User assignee = testUser("Kate", "kate@example.com");
            userRepository.save(assignee);

            Project project = owner.createProject("Backend");
            Task task = project.addTask("Implement REST API", "Add task endpoints");
            task.assignTo(assignee);
            task.startProgress();
            projectRepository.save(project);

            return new AssignedTaskIds(
                    task.getId(),
                    project.getId(),
                    assignee.getId()
            );
        });

        HttpResponse<String> response = getTask(ids.taskId());
        JsonNode body = parseJson(response.body());

        assertEquals(200, response.statusCode());
        assertEquals(ids.taskId().toString(), body.get("id").asText());
        assertEquals("Implement REST API", body.get("title").asText());
        assertEquals("Add task endpoints", body.get("description").asText());
        assertEquals("IN_PROGRESS", body.get("status").asText());
        assertEquals(ids.projectId().toString(), body.get("projectId").asText());
        assertEquals(ids.assigneeId().toString(), body.get("assigneeId").asText());
    }

    @Test
    void shouldReturn404WhenTaskDoesNotExist() throws Exception {
        UUID taskId = UUID.randomUUID();

        HttpResponse<String> response = getTask(taskId);
        JsonNode body = parseJson(response.body());

        assertEquals(404, response.statusCode());
        assertEquals(404, body.get("status").asInt());
        assertEquals("Task not found: " + taskId, body.get("message").asText());
        assertNotNull(body.get("timestamp"));
        assertTrue(body.get("errors").isArray());
        assertFalse(body.get("errors").elements().hasNext());
    }

    @Test
    void shouldReturnConflictWhenCompletingTodoTask() throws Exception {
        UUID taskId = transactionTemplate.execute(status -> {
            User owner = testUser("Anna", "anna@example.com");
            userRepository.save(owner);

            Project project = owner.createProject("Backend");
            Task task = project.addTask("Implement REST API", "Add task endpoints");
            projectRepository.save(project);

            return task.getId();
        });

        HttpResponse<String> response = completeTask(taskId);
        JsonNode body = parseJson(response.body());

        assertEquals(409, response.statusCode());
        assertEquals(409, body.get("status").asInt());

        transactionTemplate.executeWithoutResult(status -> {
            Task task = taskRepository.findById(taskId).orElseThrow();

            assertEquals(TaskStatus.TODO, task.getStatus());
            assertTrue(outboxEventRepository.findTaskCompletedEvents(taskId.toString()).isEmpty());
        });
    }

    @Test
    void shouldCompleteTaskIdempotentlyWithSingleCompletionOutboxEvent() throws Exception {
        UUID taskId = transactionTemplate.execute(status -> {
            User owner = testUser("Anna", "anna@example.com");
            userRepository.save(owner);

            User assignee = testUser("Kate", "kate@example.com");
            userRepository.save(assignee);

            Project project = owner.createProject("Backend");
            Task task = project.addTask("Implement REST API", "Add task endpoints");
            task.assignTo(assignee);
            task.startProgress();
            projectRepository.save(project);

            return task.getId();
        });

        HttpResponse<String> firstResponse = completeTask(taskId);
        HttpResponse<String> secondResponse = completeTask(taskId);

        assertEquals(204, firstResponse.statusCode());
        assertEquals(204, secondResponse.statusCode());
        assertEquals("", firstResponse.body());
        assertEquals("", secondResponse.body());

        transactionTemplate.executeWithoutResult(status -> {
            Task task = taskRepository.findById(taskId).orElseThrow();

            assertEquals(TaskStatus.DONE, task.getStatus());
            assertEquals(1, outboxEventRepository.findTaskCompletedEvents(taskId.toString()).size());
        });
    }

    private HttpResponse<String> getTask(UUID taskId) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(taskUri(taskId))
                .header("Authorization", bearerToken(jwtService)).GET()
                .build();

        return httpClient.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> completeTask(UUID taskId) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(URI.create(taskUri(taskId) + "/complete"))
                .header("Authorization", bearerToken(jwtService))
                .POST(HttpRequest.BodyPublishers.noBody())
                .build();

        return httpClient.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private URI taskUri(UUID taskId) {
        return URI.create("http://localhost:" + port + GET_TASK_PATH + taskId);
    }

    private record TaskIds(UUID taskId, UUID projectId) {
    }

    private record AssignedTaskIds(UUID taskId, UUID projectId, UUID assigneeId) {
    }
}

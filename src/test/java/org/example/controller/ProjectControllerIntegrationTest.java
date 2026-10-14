package org.example.controller;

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
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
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
import static org.example.testsupport.JsonTestHelper.readJson;
import static org.example.testsupport.JsonTestHelper.toJson;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Testcontainers
class ProjectControllerIntegrationTest {
    private static final String CREATE_TASK_PATH_PREFIX = "/api/projects/";

    private static final String CREATE_TASK_PATH_SUFFIX = "/tasks";

    private static final String CREATE_TASK_REQUEST = "requests/create-task-request.json";

    private static final String CREATE_TASK_BLANK_TITLE_REQUEST =
            "requests/create-task-blank-title-request.json";

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres =
            new PostgreSQLContainer<>("postgres:17-alpine");

    private final HttpClient httpClient = HttpClient.newHttpClient();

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
    void shouldCreateTask() throws Exception {
        UUID projectId = transactionTemplate.execute(status -> {
            User owner = new User("Anna", "anna@example.com");
            userRepository.save(owner);

            Project project = owner.createProject("Backend");
            projectRepository.save(project);

            return project.getId();
        });

        HttpResponse<String> response = createTask(projectId);
        JsonNode body = parseJson(response.body());
        UUID taskId = UUID.fromString(body.get("id").asText());

        assertEquals(201, response.statusCode());
        assertEquals(
                "/api/tasks/" + taskId,
                response.headers()
                        .firstValue("Location")
                        .orElseThrow()
        );
        assertEquals("Implement REST API", body.get("title").asText());
        assertEquals("Add task endpoints", body.get("description").asText());
        assertEquals("TODO", body.get("status").asText());
        assertEquals(projectId.toString(), body.get("projectId").asText());
        assertTrue(body.get("assigneeId").isNull());

        transactionTemplate.executeWithoutResult(status -> {
            Task foundTask = taskRepository.findById(taskId)
                    .orElseThrow();

            assertEquals("Implement REST API", foundTask.getTitle());
            assertEquals("Add task endpoints", foundTask.getDescription());
            assertEquals(TaskStatus.TODO, foundTask.getStatus());
            assertEquals(projectId, foundTask.getProject().getId());
        });
    }

    @Test
    void shouldReturnProjectTasksSortedByTitle() throws Exception {
        ProjectTaskIds ids = transactionTemplate.execute(status -> {
            User owner = new User("Anna", "anna@example.com");
            userRepository.save(owner);

            User assignee = new User("Kate", "kate@example.com");
            userRepository.save(assignee);

            Project project = owner.createProject("Backend");
            Task secondTask = project.addTask("Second task", "Second description");
            Task firstTask = project.addTask("First task", "First description");
            firstTask.assignTo(assignee);
            projectRepository.save(project);

            return new ProjectTaskIds(
                    project.getId(),
                    firstTask.getId(),
                    secondTask.getId(),
                    assignee.getId()
            );
        });

        HttpResponse<String> response = getProjectTasks(ids.projectId());
        JsonNode body = parseJson(response.body());
        JsonNode content = body.get("content");

        assertEquals(200, response.statusCode());
        assertTrue(content.isArray());
        assertEquals(2, content.size());
        assertEquals(2, body.get("totalElements").asInt());
        assertEquals(20, body.get("size").asInt());
        assertEquals(0, body.get("number").asInt());

        assertEquals(ids.firstTaskId().toString(), content.get(0).get("id").asText());
        assertEquals("First task", content.get(0).get("title").asText());
        assertEquals("First description", content.get(0).get("description").asText());
        assertEquals("TODO", content.get(0).get("status").asText());
        assertEquals(ids.projectId().toString(), content.get(0).get("projectId").asText());
        assertEquals(ids.assigneeId().toString(), content.get(0).get("assigneeId").asText());

        assertEquals(ids.secondTaskId().toString(), content.get(1).get("id").asText());
        assertEquals("Second task", content.get(1).get("title").asText());
        assertEquals("Second description", content.get(1).get("description").asText());
        assertEquals("TODO", content.get(1).get("status").asText());
        assertEquals(ids.projectId().toString(), content.get(1).get("projectId").asText());
        assertTrue(content.get(1).get("assigneeId").isNull());
    }

    @Test
    void shouldReturnSecondPageOfProjectTasks() throws Exception {
        UUID projectId = transactionTemplate.execute(status -> {
            User owner = new User("Anna", "anna@example.com");
            userRepository.save(owner);

            Project project = owner.createProject("Backend");
            project.addTask("Alpha", "Alpha description");
            project.addTask("Beta", "Beta description");
            project.addTask("Gamma", "Gamma description");
            project.addTask("Delta", "Delta description");
            project.addTask("Epsilon", "Epsilon description");
            projectRepository.save(project);

            return project.getId();
        });

        HttpResponse<String> response = getProjectTasks(
                projectId,
                "page=1&size=2&sort=title,asc"
        );
        JsonNode body = parseJson(response.body());
        JsonNode content = body.get("content");

        assertEquals(200, response.statusCode());
        assertTrue(content.isArray());
        assertEquals(2, content.size());
        assertEquals("Delta", content.get(0).get("title").asText());
        assertEquals("Epsilon", content.get(1).get("title").asText());
        assertEquals(5, body.get("totalElements").asInt());
        assertEquals(3, body.get("totalPages").asInt());
        assertEquals(1, body.get("number").asInt());
        assertEquals(2, body.get("size").asInt());
    }

    @Test
    void shouldReturnEmptyListWhenProjectHasNoTasks() throws Exception {
        UUID projectId = transactionTemplate.execute(status -> {
            User owner = new User("Anna", "anna@example.com");
            userRepository.save(owner);

            Project project = owner.createProject("Backend");
            projectRepository.save(project);

            return project.getId();
        });

        HttpResponse<String> response = getProjectTasks(projectId);
        JsonNode body = parseJson(response.body());
        JsonNode content = body.get("content");

        assertEquals(200, response.statusCode());
        assertTrue(content.isArray());
        assertEquals(0, content.size());
        assertEquals(0, body.get("totalElements").asInt());
    }

    @Test
    void shouldReturn404WhenGettingTasksForMissingProject() throws Exception {
        UUID projectId = UUID.randomUUID();

        HttpResponse<String> response = getProjectTasks(projectId);
        JsonNode body = parseJson(response.body());

        assertEquals(404, response.statusCode());
        assertEquals(404, body.get("status").asInt());
        assertEquals("Project not found: " + projectId, body.get("message").asText());
        assertNotNull(body.get("timestamp"));
        assertTrue(body.get("errors").isArray());
        assertFalse(body.get("errors").elements().hasNext());
    }

    @Test
    void shouldReturn404WhenProjectDoesNotExist() throws Exception {
        UUID projectId = UUID.randomUUID();

        HttpResponse<String> response = createTask(projectId);
        JsonNode body = parseJson(response.body());

        assertEquals(404, response.statusCode());
        assertEquals(404, body.get("status").asInt());
        assertEquals("Project not found: " + projectId, body.get("message").asText());
        assertNotNull(body.get("timestamp"));
        assertTrue(body.get("errors").isArray());
        assertFalse(body.get("errors").elements().hasNext());
        assertEquals(0, taskRepository.count());
    }

    @Test
    void shouldReturn400WhenTitleIsBlank() throws Exception {
        UUID projectId = transactionTemplate.execute(status -> {
            User owner = new User("Anna", "anna@example.com");
            userRepository.save(owner);

            Project project = owner.createProject("Backend");
            projectRepository.save(project);

            return project.getId();
        });

        HttpResponse<String> response = createTask(projectId, CREATE_TASK_BLANK_TITLE_REQUEST);
        JsonNode body = parseJson(response.body());

        assertEquals(400, response.statusCode());
        assertEquals(400, body.get("status").asInt());
        assertEquals("Validation failed", body.get("message").asText());
        assertNotNull(body.get("timestamp"));
        assertEquals("title", body.get("errors").get(0).get("field").asText());
        assertEquals("must not be blank", body.get("errors").get(0).get("message").asText());
        assertEquals(0, taskRepository.count());
    }

    private HttpResponse<String> createTask(UUID projectId) throws IOException, InterruptedException {
        return createTask(projectId, CREATE_TASK_REQUEST);
    }

    private HttpResponse<String> getProjectTasks(UUID projectId) throws IOException, InterruptedException {
        return getProjectTasks(projectId, "page=0&size=20&sort=title,asc");
    }

    private HttpResponse<String> getProjectTasks(
            UUID projectId,
            String query
    ) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(projectTasksUri(projectId, query))
                .GET()
                .build();

        return httpClient.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> createTask(
            UUID projectId,
            String requestPath
    ) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(createTaskUri(projectId))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(toJson(readJson(requestPath))))
                .build();

        return httpClient.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private URI createTaskUri(UUID projectId) {
        return URI.create(
                "http://localhost:" + port
                        + CREATE_TASK_PATH_PREFIX
                        + projectId
                        + CREATE_TASK_PATH_SUFFIX
        );
    }

    private URI projectTasksUri(UUID projectId, String query) {
        return URI.create(
                "http://localhost:" + port
                        + CREATE_TASK_PATH_PREFIX
                        + projectId
                        + CREATE_TASK_PATH_SUFFIX
                        + "?"
                        + query
        );
    }

    private record ProjectTaskIds(
            UUID projectId,
            UUID firstTaskId,
            UUID secondTaskId,
            UUID assigneeId
    ) {
    }
}

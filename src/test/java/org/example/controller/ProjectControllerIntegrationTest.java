package org.example.controller;

import static org.example.testsupport.UserTestSupport.testUser;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.hibernate.resource.jdbc.spi.StatementInspector;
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
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.example.testsupport.JsonTestHelper.parseJson;
import static org.example.testsupport.JsonTestHelper.readJson;
import static org.example.testsupport.JsonTestHelper.toJson;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "outbox.scheduler.enabled=false",
        "spring.jpa.open-in-view=false",
        "spring.jpa.properties.hibernate.generate_statistics=true",
        "spring.jpa.properties.hibernate.query.fail_on_pagination_over_collection_fetch=true",
        "spring.jpa.properties.hibernate.session_factory.statement_inspector="
                + "org.example.controller.ProjectControllerIntegrationTest$SqlCapture"
})
@Import(TestRsaKeyConfig.class)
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

    @Autowired
    private EntityManagerFactory entityManagerFactory;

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
    void shouldPageProjectsWithAllTasksWithoutNPlusOne() throws Exception {
        List<ProjectPageFixture> expected = transactionTemplate.execute(status -> {
            User owner = userRepository.save(testUser("Owner", "page-owner@example.com"));
            User assignee = userRepository.save(testUser("Assignee", "page-assignee@example.com"));
            List<ProjectPageFixture> projects = new ArrayList<>();
            int[] taskCounts = {0, 4, 3, 2, 5};
            for (int i = 0; i < taskCounts.length; i++) {
                Project project = owner.createProject("Project " + i);
                Set<UUID> taskIds = new HashSet<>();
                for (int j = 0; j < taskCounts[i]; j++) {
                    Task task = project.addTask("Task " + j, "Description " + j);
                    task.assignTo(assignee);
                    taskIds.add(task.getId());
                }
                projectRepository.save(project);
                projects.add(new ProjectPageFixture(project.getId(), project.getName(), taskIds, assignee.getId()));
            }
            return projects;
        });

        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        for (int page = 0; page < 3; page++) {
            statistics.clear();
            HttpResponse<String> response = getProjects("page=" + page + "&size=2&sort=name,asc");
            assertEquals(200, response.statusCode(), response.body());
            // ID page + count (optional on a partial last page) + one collection fetch.
            long statements = statistics.getPrepareStatementCount();
            assertTrue(statements <= 3, "Expected at most 3 SQL statements, got " + statements);
            if (page < 2) {
                assertEquals(3, statements);
            }
            JsonNode body = parseJson(response.body());
            assertEquals(5, body.get("totalElements").asInt());
            assertEquals(3, body.get("totalPages").asInt());
            assertEquals(page, body.get("number").asInt());
            assertEquals(2, body.get("size").asInt());
            JsonNode content = body.get("content");
            assertEquals(page == 2 ? 1 : 2, content.size());
            for (int i = 0; i < content.size(); i++) {
                ProjectPageFixture project = expected.get(page * 2 + i);
                JsonNode actual = content.get(i);
                assertEquals(project.id().toString(), actual.get("id").asText());
                assertEquals(project.name(), actual.get("name").asText());
                JsonNode tasks = actual.get("tasks");
                assertEquals(project.taskIds().size(), tasks.size());
                Set<UUID> actualTaskIds = new HashSet<>();
                for (JsonNode task : tasks) {
                    actualTaskIds.add(UUID.fromString(task.get("id").asText()));
                    assertEquals(project.id().toString(), task.get("projectId").asText());
                    assertEquals(project.assigneeId().toString(), task.get("assigneeId").asText());
                    assertEquals("TODO", task.get("status").asText());
                }
                assertEquals(project.taskIds(), actualTaskIds);
            }
        }

        statistics.clear();
        HttpResponse<String> response = getProjects("page=3&size=2");
        assertEquals(200, response.statusCode());
        JsonNode body = parseJson(response.body());
        assertEquals(0, body.get("content").size());
        assertEquals(5, body.get("totalElements").asInt());
        assertEquals(2, statistics.getPrepareStatementCount(), "Empty page must skip the task fetch");
    }

    @Test
    void shouldReturnEmptyProjectPage() throws Exception {
        HttpResponse<String> response = getProjects("page=0&size=10");
        assertEquals(200, response.statusCode());
        JsonNode body = parseJson(response.body());
        assertEquals(0, body.get("content").size());
        assertEquals(0, body.get("totalElements").asInt());
        assertEquals(10, body.get("size").asInt());
    }

    private HttpResponse<String> getProjects(String query) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(
                URI.create("http://localhost:" + port + "/api/projects?" + query)).header("Authorization", bearerToken(jwtService)).GET().build();
        return httpClient.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private record ProjectPageFixture(UUID id, String name, Set<UUID> taskIds, UUID assigneeId) {
    }

    @Test
    void shouldPageOnlyRequestedProjectTasksInDatabaseOrderedById() throws Exception {
        UUID projectId = transactionTemplate.execute(status -> {
            User owner = userRepository.save(testUser("Owner", "task-page-owner@example.com"));
            Project project = owner.createProject("Requested project");
            for (int i = 0; i < 25; i++) {
                project.addTask("Same title", "Task " + i);
            }
            projectRepository.save(project);
            Project other = owner.createProject("Other project");
            for (int i = 0; i < 5; i++) {
                other.addTask("Same title", "Other task " + i);
            }
            projectRepository.save(other);
            return project.getId();
        });
        List<String> expectedIds = transactionTemplate.execute(status ->
                taskRepository.findAll().stream()
                        .filter(task -> task.getProject().getId().equals(projectId))
                        .map(task -> task.getId().toString())
                        .sorted() // PostgreSQL UUID ordering is unsigned, unlike UUID.compareTo.
                        .toList());
        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();

        for (int page = 0; page < 2; page++) {
            SqlCapture.statements.clear();
            statistics.clear();
            HttpResponse<String> response = getProjectTasks(projectId, "page=" + page + "&size=20");
            assertEquals(200, response.statusCode(), response.body());
            JsonNode body = parseJson(response.body());
            assertEquals(25, body.get("totalElements").asInt());
            assertEquals(2, body.get("totalPages").asInt());
            assertEquals(page, body.get("number").asInt());
            assertEquals(20, body.get("size").asInt());
            List<String> actualIds = new ArrayList<>();
            for (JsonNode task : body.get("content")) {
                actualIds.add(task.get("id").asText());
                assertEquals(projectId.toString(), task.get("projectId").asText());
            }
            assertEquals(expectedIds.subList(page * 20, Math.min((page + 1) * 20, 25)), actualIds);
            assertEquals(0, statistics.getCollectionLoadCount(), "Project.tasks must not be loaded");
            String paginationClause = page == 0
                    ? "fetch first ? rows only"
                    : "offset ? rows fetch first ? rows only";
            assertTrue(SqlCapture.statements.stream().anyMatch(sql ->
                    sql.contains("from tasks ") && sql.contains("order by")
                            && sql.contains(paginationClause)),
                    "Task page must use SQL offset/fetch: " + SqlCapture.statements);
        }
    }

    public static class SqlCapture implements StatementInspector {
        static final List<String> statements = new CopyOnWriteArrayList<>();

        @Override
        public String inspect(String sql) {
            statements.add(sql);
            return sql;
        }
    }

    @Test
    void shouldCreateTask() throws Exception {
        UUID projectId = transactionTemplate.execute(status -> {
            User owner = testUser("Anna", "anna@example.com");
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
            User owner = testUser("Anna", "anna@example.com");
            userRepository.save(owner);

            User assignee = testUser("Kate", "kate@example.com");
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
            User owner = testUser("Anna", "anna@example.com");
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
            User owner = testUser("Anna", "anna@example.com");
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
            User owner = testUser("Anna", "anna@example.com");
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
                .header("Authorization", bearerToken(jwtService)).GET()
                .build();

        return httpClient.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> createTask(
            UUID projectId,
            String requestPath
    ) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(createTaskUri(projectId))
                .header("Content-Type", "application/json")
                .header("Authorization", bearerToken(jwtService))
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

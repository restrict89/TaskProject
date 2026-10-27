package org.example.controller;

import org.example.application.ProjectService;
import org.example.domain.TaskPriority;
import org.example.domain.TaskStatus;
import org.example.dto.request.CreateTaskRequest;
import org.example.dto.response.TaskResponse;
import org.example.exception.ProjectNotFoundException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.boot.security.oauth2.client.autoconfigure.servlet.OAuth2ClientWebSecurityAutoConfiguration;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.UUID;

import static org.example.testsupport.JsonTestHelper.readJson;
import static org.example.testsupport.JsonTestHelper.toJson;
import static org.hamcrest.Matchers.empty;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = ProjectController.class,
        excludeAutoConfiguration = OAuth2ClientWebSecurityAutoConfiguration.class)
class ProjectControllerTest {
    private static final String GET_PROJECT_TASKS_URL = "/api/projects/{projectId}/tasks";

    private static final String CREATE_TASK_URL = "/api/projects/{projectId}/tasks";

    private static final String CREATE_TASK_REQUEST = "requests/create-task-request.json";

    private static final String CREATE_TASK_BLANK_TITLE_REQUEST =
            "requests/create-task-blank-title-request.json";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ProjectService projectService;

    @Test
    void shouldReturn200WhenGettingProjectTasks() throws Exception {
        UUID projectId = UUID.randomUUID();
        UUID firstTaskId = UUID.randomUUID();
        UUID secondTaskId = UUID.randomUUID();

        when(projectService.getProjectTasks(eq(projectId), any()))
                .thenReturn(new PageImpl<>(
                        List.of(
                        new TaskResponse(
                                firstTaskId,
                                "First task",
                                "First description",
                                TaskStatus.TODO,
                                projectId,
                                null
                        ),
                        new TaskResponse(
                                secondTaskId,
                                "Second task",
                                "Second description",
                                TaskStatus.IN_PROGRESS,
                                projectId,
                                UUID.randomUUID()
                        )
                        ),
                        PageRequest.of(0, 20),
                        2
                ));

        mockMvc.perform(get(GET_PROJECT_TASKS_URL, projectId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(firstTaskId.toString()))
                .andExpect(jsonPath("$.content[0].title").value("First task"))
                .andExpect(jsonPath("$.content[0].description").value("First description"))
                .andExpect(jsonPath("$.content[0].status").value("TODO"))
                .andExpect(jsonPath("$.content[0].projectId").value(projectId.toString()))
                .andExpect(jsonPath("$.content[0].assigneeId").isEmpty())
                .andExpect(jsonPath("$.content[1].id").value(secondTaskId.toString()))
                .andExpect(jsonPath("$.content[1].title").value("Second task"))
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.size").value(20))
                .andExpect(jsonPath("$.number").value(0));

        verify(projectService).getProjectTasks(eq(projectId), any());
    }

    @Test
    void shouldReturn201WhenTaskCreated() throws Exception {
        UUID projectId = UUID.randomUUID();
        UUID taskId = UUID.randomUUID();

        TaskResponse response = new TaskResponse(
                taskId,
                "Implement REST API",
                "Add task endpoints",
                TaskStatus.TODO,
                projectId,
                null
        );

        when(projectService.createTask(
                eq(projectId),
                eq(new CreateTaskRequest("Implement REST API", "Add task endpoints", TaskPriority.MEDIUM))
        )).thenReturn(response);

        mockMvc.perform(post(CREATE_TASK_URL, projectId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(readJson(CREATE_TASK_REQUEST))))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/tasks/" + taskId))
                .andExpect(jsonPath("$.id").value(taskId.toString()))
                .andExpect(jsonPath("$.title").value("Implement REST API"))
                .andExpect(jsonPath("$.description").value("Add task endpoints"))
                .andExpect(jsonPath("$.status").value("TODO"))
                .andExpect(jsonPath("$.projectId").value(projectId.toString()))
                .andExpect(jsonPath("$.assigneeId").isEmpty());

        verify(projectService).createTask(
                projectId,
                new CreateTaskRequest("Implement REST API", "Add task endpoints", TaskPriority.MEDIUM)
        );
    }

    @Test
    void shouldReturn400WhenTitleIsBlank() throws Exception {
        UUID projectId = UUID.randomUUID();

        mockMvc.perform(post(CREATE_TASK_URL, projectId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(readJson(CREATE_TASK_BLANK_TITLE_REQUEST))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Validation failed"))
                .andExpect(jsonPath("$.errors[0].field").value("title"))
                .andExpect(jsonPath("$.errors[0].message").value("must not be blank"))
                .andExpect(jsonPath("$.timestamp").exists());

        verifyNoInteractions(projectService);
    }

    @Test
    void shouldReturn400WithAllowedValuesWhenPriorityIsInvalid() throws Exception {
        UUID projectId = UUID.randomUUID();

        mockMvc.perform(post(CREATE_TASK_URL, projectId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Implement REST API","priority":"URGENT"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Invalid request body"))
                .andExpect(jsonPath("$.errors[0].field").value("priority"))
                .andExpect(jsonPath("$.errors[0].message").value("must be one of: LOW, MEDIUM, HIGH"))
                .andExpect(jsonPath("$.timestamp").exists());

        verifyNoInteractions(projectService);
    }

    @Test
    void shouldReturn404WhenProjectDoesNotExist() throws Exception {
        UUID projectId = UUID.randomUUID();
        CreateTaskRequest request = new CreateTaskRequest(
                "Implement REST API",
                "Add task endpoints",
                TaskPriority.MEDIUM
        );

        doThrow(new ProjectNotFoundException(projectId))
                .when(projectService)
                .createTask(projectId, request);

        mockMvc.perform(post(CREATE_TASK_URL, projectId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(readJson(CREATE_TASK_REQUEST))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("Project not found: " + projectId))
                .andExpect(jsonPath("$.timestamp").exists())
                .andExpect(jsonPath("$.errors").value(empty()));

        verify(projectService).createTask(projectId, request);
    }
}

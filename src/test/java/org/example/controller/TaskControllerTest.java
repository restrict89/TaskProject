package org.example.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.example.application.TaskService;
import org.example.exception.TaskNotFoundException;
import org.example.exception.UserNotFoundException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.boot.security.oauth2.client.autoconfigure.servlet.OAuth2ClientWebSecurityAutoConfiguration;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.example.testsupport.JsonTestHelper.*;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.notNullValue;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = TaskController.class,
        excludeAutoConfiguration = OAuth2ClientWebSecurityAutoConfiguration.class)
class TaskControllerTest {

    private static final String ASSIGN_TASK_URL = "/api/tasks/{taskId}/assignee";

    private static final String ASSIGN_TASK_REQUEST = "requests/assign-task-request.json";

    private static final String EMPTY_REQUEST = "requests/empty-request.json";

    private static final String INVALID_USER_ID_REQUEST = "requests/invalid-user-id-request.json";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private TaskService taskService;

    @Test
    void shouldReturn204WhenTaskAssigned() throws Exception {
        UUID taskId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();

        mockMvc.perform(put(ASSIGN_TASK_URL, taskId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(assignTaskRequest(userId)))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        verify(taskService).assign(taskId, userId);
    }

    @Test
    void shouldReturn400WhenUserIdIsMissing() throws Exception {
        UUID taskId = UUID.randomUUID();

        mockMvc.perform(put(ASSIGN_TASK_URL, taskId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(readJson(EMPTY_REQUEST))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Validation failed"))
                .andExpect(jsonPath("$.errors[0].field").value("userId"))
                .andExpect(jsonPath("$.errors[0].message").value("must not be null"))
                .andExpect(jsonPath("$.timestamp").exists());

        verifyNoInteractions(taskService);
    }

    @Test
    void shouldReturn400WhenUserIdIsInvalid() throws Exception {
        UUID taskId = UUID.randomUUID();

        mockMvc.perform(put(ASSIGN_TASK_URL, taskId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(readJson(INVALID_USER_ID_REQUEST))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Malformed or invalid JSON request"))
                .andExpect(jsonPath("$.timestamp").value(notNullValue()))
                .andExpect(jsonPath("$.errors").isEmpty());

        verifyNoInteractions(taskService);
    }

    @Test
    void shouldReturn404WhenTaskDoesNotExist() throws Exception {
        UUID taskId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();

        doThrow(new TaskNotFoundException(taskId))
                .when(taskService)
                .assign(taskId, userId);

        mockMvc.perform(put(ASSIGN_TASK_URL, taskId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(assignTaskRequest(userId)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("Task not found: " + taskId))
                .andExpect(jsonPath("$.timestamp").value(notNullValue()))
                .andExpect(jsonPath("$.errors").value(empty()));

        verify(taskService).assign(taskId, userId);
    }

    @Test
    void shouldReturn404WhenUserDoesNotExist() throws Exception {
        UUID taskId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();

        doThrow(new UserNotFoundException(userId))
                .when(taskService)
                .assign(taskId, userId);

        mockMvc.perform(put(ASSIGN_TASK_URL, taskId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(assignTaskRequest(userId)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("User not found: " + userId))
                .andExpect(jsonPath("$.timestamp").value(notNullValue()))
                .andExpect(jsonPath("$.errors").value(empty()));

        verify(taskService).assign(taskId, userId);
    }

    private static String assignTaskRequest(UUID userId) {
        JsonNode request = readJson(ASSIGN_TASK_REQUEST);
        ((ObjectNode) request).put("userId", userId.toString());

        return toJson(request);
    }
}

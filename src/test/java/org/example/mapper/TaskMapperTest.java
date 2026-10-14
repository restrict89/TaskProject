package org.example.mapper;

import org.example.domain.Project;
import org.example.domain.Task;
import org.example.domain.TaskStatus;
import org.example.domain.User;
import org.example.dto.response.TaskResponse;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class TaskMapperTest {
    private final TaskMapper taskMapper = Mappers.getMapper(TaskMapper.class);

    @Test
    void mapsTaskToTaskResponse() {
        User owner = new User("Anna", "anna@example.com");
        User assignee = new User("Kate", "kate@example.com");
        Project project = owner.createProject("Backend");
        Task task = project.addTask("Implement REST API", "Add task endpoints");
        task.assignTo(assignee);
        task.startProgress();

        TaskResponse response = taskMapper.toResponse(task);

        assertEquals(task.getId(), response.id());
        assertEquals("Implement REST API", response.title());
        assertEquals("Add task endpoints", response.description());
        assertEquals(TaskStatus.IN_PROGRESS, response.status());
        assertEquals(project.getId(), response.projectId());
        assertEquals(assignee.getId(), response.assigneeId());
    }

    @Test
    void mapsTaskWithoutAssigneeToNullAssigneeId() {
        User owner = new User("Anna", "anna@example.com");
        Project project = owner.createProject("Backend");
        Task task = project.addTask("Implement REST API", "Add task endpoints");

        TaskResponse response = taskMapper.toResponse(task);

        assertEquals(task.getId(), response.id());
        assertEquals(project.getId(), response.projectId());
        assertNull(response.assigneeId());
    }
}

package org.example.mapper;

import org.example.domain.Project;
import org.example.domain.Task;
import org.example.domain.TaskStatus;
import org.example.domain.User;
import org.example.dto.response.ProjectResponse;
import org.example.dto.response.TaskResponse;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

import static org.assertj.core.api.Assertions.assertThat;

@SpringJUnitConfig(ProjectMapperTest.MapperConfig.class)
class ProjectMapperTest {

    @Autowired
    private ProjectMapper projectMapper;

    @Test
    void mapsProjectWithAssignedAndUnassignedTasks() {
        User owner = new User("Anna", "anna@example.com");
        User assignee = new User("Kate", "kate@example.com");
        Project project = owner.createProject("Backend");
        Task assigned = project.addTask("Implement API", "Add endpoints");
        assigned.assignTo(assignee);
        assigned.startProgress();
        Task unassigned = project.addTask("Write documentation", "Describe endpoints");

        ProjectResponse response = projectMapper.toResponse(project);

        assertThat(response.id()).isEqualTo(project.getId());
        assertThat(response.name()).isEqualTo("Backend");
        assertThat(response.tasks()).containsExactly(
                new TaskResponse(assigned.getId(), "Implement API", "Add endpoints",
                        TaskStatus.IN_PROGRESS, project.getId(), assignee.getId()),
                new TaskResponse(unassigned.getId(), "Write documentation", "Describe endpoints",
                        TaskStatus.TODO, project.getId(), null));
    }

    @Test
    void mapsProjectWithoutTasksToEmptyList() {
        Project project = new User("Anna", "anna@example.com").createProject("Empty project");

        ProjectResponse response = projectMapper.toResponse(project);

        assertThat(response.id()).isEqualTo(project.getId());
        assertThat(response.name()).isEqualTo("Empty project");
        assertThat(response.tasks()).isNotNull().isEmpty();
    }

    @Test
    void mapsNullProjectToNull() {
        assertThat(projectMapper.toResponse(null)).isNull();
    }

    @Configuration(proxyBeanMethods = false)
    @ComponentScan(basePackageClasses = ProjectMapper.class)
    static class MapperConfig {
    }
}

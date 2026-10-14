package org.example.application;

import org.example.domain.Project;
import org.example.domain.Task;
import org.example.domain.User;
import org.example.dto.request.CreateTaskRequest;
import org.example.dto.response.TaskResponse;
import org.example.exception.ProjectNotFoundException;
import org.example.exception.TaskNotFoundException;
import org.example.exception.UserNotFoundException;
import org.example.mapper.TaskMapper;
import org.example.repository.ProjectRepository;
import org.example.repository.TaskRepository;
import org.example.repository.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

@Service
public class ProjectService {

    private final ProjectRepository projectRepository;
    private final UserRepository userRepository;
    private final TaskRepository taskRepository;
    private final TaskMapper taskMapper;

    public ProjectService(
            ProjectRepository projectRepository,
            UserRepository userRepository,
            TaskRepository taskRepository,
            TaskMapper taskMapper
    ) {
        this.projectRepository = Objects.requireNonNull(
                projectRepository, "projectRepository"
        );
        this.userRepository = Objects.requireNonNull(
                userRepository, "userRepository"
        );
        this.taskRepository = Objects.requireNonNull(
                taskRepository, "taskRepository"
        );
        this.taskMapper = Objects.requireNonNull(
                taskMapper, "taskMapper"
        );
    }

    @Transactional
    public UUID createProject(UUID ownerId, String name) {
        Objects.requireNonNull(ownerId, "ownerId");

        User owner = userRepository.findById(ownerId)
                .orElseThrow(() -> new UserNotFoundException(ownerId));

        Project project = owner.createProject(name);

        projectRepository.save(project);

        return project.getId();
    }

    @Transactional
    public UUID addTask(UUID projectId, String title, String description) {
        Objects.requireNonNull(projectId, "projectId");

        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new ProjectNotFoundException(projectId));

        Task task = project.addTask(title, description);

        return task.getId();
    }

    @Transactional
    public TaskResponse createTask(
            UUID projectId,
            CreateTaskRequest request
    ) {
        Objects.requireNonNull(projectId, "projectId");
        Objects.requireNonNull(request, "request");

        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new ProjectNotFoundException(projectId));

        Task task = project.addTask(request.title(), request.description());

        return taskMapper.toResponse(task);
    }

    @Transactional(readOnly = true)
    public List<TaskResponse> getProjectTasks(UUID projectId) {
        Objects.requireNonNull(projectId, "projectId");

        if (!projectRepository.existsById(projectId)) {
            throw new ProjectNotFoundException(projectId);
        }

        List<Task> tasks = taskRepository.findByProjectIdWithProjectAndAssignee(projectId);

        return taskMapper.toResponseList(tasks);
    }

    @Transactional(readOnly = true)
    public Page<TaskResponse> getProjectTasks(UUID projectId, Pageable pageable) {
        Objects.requireNonNull(projectId, "projectId");
        Objects.requireNonNull(pageable, "pageable");

        if (!projectRepository.existsById(projectId)) {
            throw new ProjectNotFoundException(projectId);
        }

        Page<Task> tasks = taskRepository.findByProjectId(projectId, pageable);

        return tasks.map(taskMapper::toResponse);
    }

    @Transactional
    public void removeTask(UUID projectId, UUID taskId) {
        Objects.requireNonNull(projectId, "projectId");
        Objects.requireNonNull(taskId, "taskId");

        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new ProjectNotFoundException(projectId));

        Task task = taskRepository.findById(taskId)
                .orElseThrow(() -> new TaskNotFoundException(taskId));

        project.removeTask(task);
    }
}

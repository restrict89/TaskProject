package org.example.application;

import org.example.domain.Project;
import org.example.domain.Task;
import org.example.domain.User;
import org.example.exception.ProjectNotFoundException;
import org.example.exception.TaskNotFoundException;
import org.example.exception.UserNotFoundException;
import org.example.repository.ProjectRepository;
import org.example.repository.TaskRepository;
import org.example.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;
import java.util.UUID;

@Service
public class ProjectService {

    private final ProjectRepository projectRepository;
    private final UserRepository userRepository;
    private final TaskRepository taskRepository;

    public ProjectService(ProjectRepository projectRepository, UserRepository userRepository, TaskRepository taskRepository) {
        this.projectRepository = Objects.requireNonNull(
                projectRepository, "projectRepository"
        );
        this.userRepository = Objects.requireNonNull(
                userRepository, "userRepository"
        );
        this.taskRepository = taskRepository;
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
        taskRepository.save(task);

        return task.getId();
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

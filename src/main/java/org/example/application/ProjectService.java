package org.example.application;

import lombok.RequiredArgsConstructor;
import org.redisson.api.RedissonClient;
import org.redisson.api.RLock;
import org.example.domain.Project;
import org.example.domain.Task;
import org.example.domain.User;
import org.example.dto.request.CreateTaskRequest;
import org.example.dto.response.TaskResponse;
import org.example.dto.response.ProjectResponse;
import org.example.exception.ProjectNotFoundException;
import org.example.exception.TaskNotFoundException;
import org.example.exception.UserNotFoundException;
import org.example.mapper.ProjectMapper;
import org.example.mapper.TaskMapper;
import org.example.repository.ProjectRepository;
import org.example.repository.TaskRepository;
import org.example.repository.UserRepository;
import org.springframework.cache.CacheManager;
import org.springframework.cache.Cache;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ProjectService {

    private final ProjectRepository projectRepository;
    private final UserRepository userRepository;
    private final TaskRepository taskRepository;
    private final TaskMapper taskMapper;
    private final ProjectMapper projectMapper;
    private final RedissonClient redissonClient;
    private final CacheManager cacheManager;
    private final TransactionTemplate transactionTemplate;

    public ProjectResponse getProjectWithLock(UUID projectId) {
        Objects.requireNonNull(projectId, "projectId");
        Cache cache = Objects.requireNonNull(cacheManager.getCache("projects"), "projects cache");
        ProjectResponse cached = cache.get(projectId, ProjectResponse.class);
        if (cached != null) {
            return cached;
        }

        RLock lock = redissonClient.getLock("lock:projects:" + projectId);
        boolean acquired;
        try {
            acquired = lock.tryLock(2, TimeUnit.SECONDS);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while waiting for project lock: " + projectId, exception);
        }
        if (!acquired) {
            cached = cache.get(projectId, ProjectResponse.class);
            if (cached != null) {
                return cached;
            }
            throw new IllegalStateException("Timed out waiting for project lock: " + projectId);
        }
        try {
            cached = cache.get(projectId, ProjectResponse.class);
            if (cached != null) {
                return cached;
            }

            TransactionTemplate readTransaction = new TransactionTemplate(
                    Objects.requireNonNull(transactionTemplate.getTransactionManager()));
            readTransaction.setReadOnly(true);
            readTransaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
            // The deferred cache put completes on commit, before execute returns and unlock runs.
            return readTransaction.execute(status -> {
                Project project = projectRepository.findById(projectId)
                        .orElseThrow(() -> new ProjectNotFoundException(projectId));
                ProjectResponse response = projectMapper.toResponse(project);
                cache.put(projectId, response);
                return response;
            });
        } finally {
            lock.unlock();
        }
    }

    @Cacheable(cacheNames = "projects", key = "#projectId")
    @Transactional(readOnly = true)
    public ProjectResponse getProject(UUID projectId) {
        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new ProjectNotFoundException(projectId));

        return projectMapper.toResponse(project);
    }

    @Transactional(readOnly = true)
    public Page<ProjectResponse> getProjects(Pageable pageable) {
        Objects.requireNonNull(pageable, "pageable");
        Sort sort = pageable.getSort();
        if (sort.getOrderFor("id") == null) {
            sort = sort.and(Sort.by("id"));
        }
        Pageable orderedPageable = pageable.isPaged()
                ? PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), sort)
                : Pageable.unpaged(sort);
        Page<UUID> ids = projectRepository.findProjectIds(orderedPageable);
        if (ids.isEmpty()) {
            return new PageImpl<>(List.of(), orderedPageable, ids.getTotalElements());
        }

        Map<UUID, Project> projects = projectRepository.findAllWithTasksByIdIn(ids.getContent())
                .stream()
                .collect(Collectors.toMap(Project::getId, Function.identity()));

        // IN does not preserve order: build the response in the ID page's order.
        return ids.map(id -> {
            Project project = projects.get(id);
            return new ProjectResponse(project.getId(), project.getName(),
                    taskMapper.toResponseList(project.getTasks()));
        });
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

    @CacheEvict(cacheNames = "projects", key = "#projectId", beforeInvocation = false)
    @Transactional
    public void updateProject(UUID projectId, String name) {
        Objects.requireNonNull(projectId, "projectId");

        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new ProjectNotFoundException(projectId));

        project.rename(name);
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

        Sort sort = pageable.getSort();
        if (sort.getOrderFor("id") == null) {
            sort = sort.and(Sort.by("id"));
        }
        Pageable orderedPageable = pageable.isPaged()
                ? PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), sort)
                : Pageable.unpaged(sort);
        Page<Task> tasks = taskRepository.findByProjectId(projectId, orderedPageable);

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

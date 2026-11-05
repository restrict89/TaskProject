package org.example.application;

import static org.example.testsupport.UserTestSupport.testUser;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityTransaction;
import org.example.domain.Project;
import org.example.domain.Task;
import org.example.domain.TaskPriority;
import org.example.domain.User;
import org.example.dto.request.CreateTaskRequest;
import org.example.dto.response.TaskResponse;
import org.example.mapper.TaskMapper;
import org.redisson.api.RedissonClient;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.cache.concurrent.ConcurrentMapCacheManager;
import org.example.mapper.ProjectMapper;
import org.example.mapper.ProjectMapperImpl;
import org.example.repository.ProjectRepository;
import org.example.repository.TaskRepository;
import org.example.repository.UserRepository;
import org.example.testsupport.HibernateTestSupport;
import org.hibernate.SessionFactory;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;
import org.springframework.data.jpa.repository.support.JpaRepositoryFactory;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static org.example.testsupport.RepositoryTestSupport.repositoryProxy;
import static org.example.testsupport.RepositoryTestSupport.unusedTaskRepository;
import static org.example.testsupport.RepositoryTestSupport.userRepository;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

class ProjectServiceTest {
    private static final TaskMapper TASK_MAPPER = Mappers.getMapper(TaskMapper.class);
    private static final ProjectMapper PROJECT_MAPPER = new ProjectMapperImpl(TASK_MAPPER);

    @Test
    void createProjectCreatesProjectForOwnerAndSavesIt() {
        User owner = testUser("Alice", "alice@example.com");
        AtomicReference<Project> savedProject = new AtomicReference<>();
        ProjectService projectService = new ProjectService(
                projectRepository(savedProject),
                userRepository(owner),
                unusedTaskRepository(),
                TASK_MAPPER, PROJECT_MAPPER,
                mock(RedissonClient.class), new ConcurrentMapCacheManager("projects"), mock(TransactionTemplate.class)
        );

        UUID projectId = projectService.createProject(owner.getId(), "Task tracker");

        Project project = savedProject.get();
        assertEquals(project.getId(), projectId);
        assertEquals("Task tracker", project.getName());
        assertSame(owner, project.getOwner());
    }

    @Test
    void addTaskAddsTaskToProjectAndReturnsTaskId() {
        User owner = testUser("Alice", "alice@example.com");
        Project project = owner.createProject("Task tracker");
        AtomicReference<Project> savedProject = new AtomicReference<>();
        ProjectService projectService = new ProjectService(
                projectRepository(project, savedProject),
                userRepository(owner),
                unusedTaskRepository(),
                TASK_MAPPER, PROJECT_MAPPER,
                mock(RedissonClient.class), new ConcurrentMapCacheManager("projects"), mock(TransactionTemplate.class)
        );

        UUID taskId = projectService.addTask(
                project.getId(),
                "Create service test",
                "Check ProjectService.addTask"
        );

        assertTrue(savedProject.get() == null, "addTask must not save project directly");
        assertEquals(1, project.getTasks().size());

        Task task = project.getTasks().getFirst();
        assertEquals(task.getId(), taskId);
        assertEquals("Create service test", task.getTitle());
        assertEquals("Check ProjectService.addTask", task.getDescription());
        assertSame(project, task.getProject());
    }

    @Test
    void createTaskAddsTaskToProjectAndReturnsTaskResponse() {
        User owner = testUser("Alice", "alice@example.com");
        Project project = owner.createProject("Task tracker");
        AtomicReference<Project> savedProject = new AtomicReference<>();
        ProjectService projectService = new ProjectService(
                projectRepository(project, savedProject),
                userRepository(owner),
                unusedTaskRepository(),
                TASK_MAPPER, PROJECT_MAPPER,
                mock(RedissonClient.class), new ConcurrentMapCacheManager("projects"), mock(TransactionTemplate.class)
        );

        TaskResponse response = projectService.createTask(
                project.getId(),
                new CreateTaskRequest(
                        "Create REST endpoint",
                        "Return created task response",
                        TaskPriority.MEDIUM
                )
        );

        assertTrue(savedProject.get() == null, "createTask must not save project directly");
        assertEquals(1, project.getTasks().size());

        Task task = project.getTasks().getFirst();
        assertEquals(task.getId(), response.id());
        assertEquals("Create REST endpoint", response.title());
        assertEquals("Return created task response", response.description());
        assertEquals(task.getStatus(), response.status());
        assertEquals(project.getId(), response.projectId());
        assertNull(response.assigneeId());
    }

    @Test
    void getProjectTasksReturnsTaskResponses() {
        User owner = testUser("Alice", "alice@example.com");
        User assignee = testUser("Kate", "kate@example.com");
        Project project = owner.createProject("Task tracker");
        Task firstTask = project.addTask("First task", "First description");
        firstTask.assignTo(assignee);
        Task secondTask = project.addTask("Second task", "Second description");
        AtomicReference<Project> savedProject = new AtomicReference<>();
        ProjectService projectService = new ProjectService(
                projectRepository(project, savedProject),
                userRepository(owner),
                taskRepository(List.of(firstTask, secondTask)),
                TASK_MAPPER, PROJECT_MAPPER,
                mock(RedissonClient.class), new ConcurrentMapCacheManager("projects"), mock(TransactionTemplate.class)
        );

        List<TaskResponse> responses = projectService.getProjectTasks(project.getId());

        assertEquals(2, responses.size());
        assertEquals(firstTask.getId(), responses.get(0).id());
        assertEquals("First task", responses.get(0).title());
        assertEquals("First description", responses.get(0).description());
        assertEquals(project.getId(), responses.get(0).projectId());
        assertEquals(assignee.getId(), responses.get(0).assigneeId());

        assertEquals(secondTask.getId(), responses.get(1).id());
        assertEquals("Second task", responses.get(1).title());
        assertEquals("Second description", responses.get(1).description());
        assertEquals(project.getId(), responses.get(1).projectId());
        assertNull(responses.get(1).assigneeId());
    }

    @Test
    void getProjectTasksReturnsEmptyListWhenProjectHasNoTasks() {
        User owner = testUser("Alice", "alice@example.com");
        Project project = owner.createProject("Task tracker");
        AtomicReference<Project> savedProject = new AtomicReference<>();
        ProjectService projectService = new ProjectService(
                projectRepository(project, savedProject),
                userRepository(owner),
                taskRepository(List.of()),
                TASK_MAPPER, PROJECT_MAPPER,
                mock(RedissonClient.class), new ConcurrentMapCacheManager("projects"), mock(TransactionTemplate.class)
        );

        List<TaskResponse> responses = projectService.getProjectTasks(project.getId());

        assertTrue(responses.isEmpty());
    }

    @Test
    void removeTaskRemovesTaskFromProjectWithoutSavingProject() {
        User owner = testUser("Alice", "alice@example.com");
        Project project = owner.createProject("Task tracker");
        Task task = project.addTask("Remove me", "");
        AtomicReference<Project> savedProject = new AtomicReference<>();
        ProjectService projectService = new ProjectService(
                projectRepository(project, savedProject),
                userRepository(owner),
                taskRepository(task),
                TASK_MAPPER, PROJECT_MAPPER,
                mock(RedissonClient.class), new ConcurrentMapCacheManager("projects"), mock(TransactionTemplate.class)
        );

        projectService.removeTask(project.getId(), task.getId());

        assertTrue(savedProject.get() == null, "removeTask must not call save()");
        assertTrue(project.getTasks().isEmpty());
    }

    @Test
    void removeTaskDeletesOrphanTaskAfterCommit() {
        User owner = testUser("Alice", "alice@example.com");
        Project project = owner.createProject("Task tracker");
        Task removedTask = project.addTask("Remove me", "");
        Task keptTask = project.addTask("Keep me", "");

        try (SessionFactory sessionFactory = HibernateTestSupport.sessionFactory()) {
            persistInitialData(sessionFactory, owner, project);

            try (EntityManager entityManager = sessionFactory.createEntityManager()) {
                EntityTransaction transaction = entityManager.getTransaction();
                transaction.begin();

                ProjectService projectService = new ProjectService(
                        new JpaRepositoryFactory(entityManager).getRepository(ProjectRepository.class),
                        new JpaRepositoryFactory(entityManager).getRepository(UserRepository.class),
                        new JpaRepositoryFactory(entityManager).getRepository(TaskRepository.class),
                        TASK_MAPPER, PROJECT_MAPPER,
                        mock(RedissonClient.class), new ConcurrentMapCacheManager("projects"), mock(TransactionTemplate.class)
                );

                projectService.removeTask(project.getId(), removedTask.getId());

                transaction.commit();
            }

            try (EntityManager entityManager = sessionFactory.createEntityManager()) {
                Project savedProject = entityManager.find(Project.class, project.getId());

                assertNotNull(savedProject);
                assertEquals(1, savedProject.getTasks().size());
                assertEquals(keptTask.getId(), savedProject.getTasks().getFirst().getId());
                assertNull(entityManager.find(Task.class, removedTask.getId()));
                assertNotNull(entityManager.find(Task.class, keptTask.getId()));
            }
        }
    }

    private static ProjectRepository projectRepository(
            AtomicReference<Project> savedProject
    ) {
        return projectRepository(null, savedProject);
    }

    private static ProjectRepository projectRepository(
            Project project,
            AtomicReference<Project> savedProject
    ) {
        return repositoryProxy(ProjectRepository.class, invocation -> {
            String methodName = invocation.method().getName();
            if (methodName.equals("findById")) {
                UUID projectId = (UUID) invocation.arguments()[0];
                return project != null && project.getId().equals(projectId)
                        ? Optional.of(project)
                        : Optional.empty();
            }
            if (methodName.equals("existsById")) {
                UUID projectId = (UUID) invocation.arguments()[0];
                return project != null && project.getId().equals(projectId);
            }
            if (methodName.equals("save")) {
                savedProject.set((Project) invocation.arguments()[0]);
                return savedProject.get();
            }
            throw new UnsupportedOperationException(methodName);
        });
    }

    private static TaskRepository taskRepository(Task task) {
        return taskRepository(List.of(task));
    }

    private static TaskRepository taskRepository(List<Task> tasks) {
        return repositoryProxy(TaskRepository.class, invocation -> {
            String methodName = invocation.method().getName();
            if (methodName.equals("findById")) {
                UUID taskId = (UUID) invocation.arguments()[0];
                return tasks.stream()
                        .filter(task -> task.getId().equals(taskId))
                        .findFirst();
            }
            if (methodName.equals("findByProjectIdWithProjectAndAssignee")) {
                UUID projectId = (UUID) invocation.arguments()[0];
                return tasks.stream()
                        .filter(task -> task.getProject().getId().equals(projectId))
                        .toList();
            }
            if (methodName.equals("save") || methodName.equals("delete")) {
                throw new AssertionError("removeTask must not call " + methodName + "()");
            }
            throw new UnsupportedOperationException(methodName);
        });
    }

    private static void persistInitialData(
            SessionFactory sessionFactory,
            User owner,
            Project project
    ) {
        try (EntityManager entityManager = sessionFactory.createEntityManager()) {
            EntityTransaction transaction = entityManager.getTransaction();
            transaction.begin();
            entityManager.persist(owner);
            entityManager.persist(project);
            transaction.commit();
        }
    }
}

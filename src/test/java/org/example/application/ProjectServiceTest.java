package org.example.application;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityTransaction;
import org.example.domain.Project;
import org.example.domain.Task;
import org.example.domain.User;
import org.example.repository.ProjectRepository;
import org.example.repository.TaskRepository;
import org.example.repository.UserRepository;
import org.example.testsupport.HibernateTestSupport;
import org.hibernate.SessionFactory;
import org.junit.jupiter.api.Test;
import org.springframework.data.jpa.repository.support.JpaRepositoryFactory;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProjectServiceTest {
    @Test
    void createProjectCreatesProjectForOwnerAndSavesIt() {
        User owner = new User("Alice", "alice@example.com");
        AtomicReference<Project> savedProject = new AtomicReference<>();
        ProjectService projectService = new ProjectService(
                projectRepository(savedProject),
                userRepository(owner),
                unusedTaskRepository()
        );

        UUID projectId = projectService.createProject(owner.getId(), "Task tracker");

        Project project = savedProject.get();
        assertEquals(project.getId(), projectId);
        assertEquals("Task tracker", project.getName());
        assertSame(owner, project.getOwner());
    }

    @Test
    void addTaskAddsTaskToProjectAndReturnsTaskId() {
        User owner = new User("Alice", "alice@example.com");
        Project project = owner.createProject("Task tracker");
        AtomicReference<Project> savedProject = new AtomicReference<>();
        AtomicReference<Task> savedTask = new AtomicReference<>();
        ProjectService projectService = new ProjectService(
                projectRepository(project, savedProject),
                userRepository(owner),
                taskRepository(savedTask)
        );

        UUID taskId = projectService.addTask(
                project.getId(),
                "Create service test",
                "Check ProjectService.addTask"
        );

        assertTrue(savedProject.get() == null, "addTask must not save project directly");
        assertEquals(1, project.getTasks().size());

        Task task = project.getTasks().getFirst();
        assertSame(task, savedTask.get());
        assertEquals(task.getId(), taskId);
        assertEquals("Create service test", task.getTitle());
        assertEquals("Check ProjectService.addTask", task.getDescription());
        assertSame(project, task.getProject());
    }

    @Test
    void removeTaskRemovesTaskFromProjectWithoutSavingProject() {
        User owner = new User("Alice", "alice@example.com");
        Project project = owner.createProject("Task tracker");
        Task task = project.addTask("Remove me", "");
        AtomicReference<Project> savedProject = new AtomicReference<>();
        ProjectService projectService = new ProjectService(
                projectRepository(project, savedProject),
                userRepository(owner),
                taskRepository(task)
        );

        projectService.removeTask(project.getId(), task.getId());

        assertTrue(savedProject.get() == null, "removeTask must not call save()");
        assertTrue(project.getTasks().isEmpty());
    }

    @Test
    void removeTaskDeletesOrphanTaskAfterCommit() {
        User owner = new User("Alice", "alice@example.com");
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
                        new JpaRepositoryFactory(entityManager).getRepository(TaskRepository.class)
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
            if (methodName.equals("save")) {
                savedProject.set((Project) invocation.arguments()[0]);
                return savedProject.get();
            }
            throw new UnsupportedOperationException(methodName);
        });
    }

    private static TaskRepository taskRepository(Task task) {
        return repositoryProxy(TaskRepository.class, invocation -> {
            String methodName = invocation.method().getName();
            if (methodName.equals("findById")) {
                UUID taskId = (UUID) invocation.arguments()[0];
                return task.getId().equals(taskId)
                        ? Optional.of(task)
                        : Optional.empty();
            }
            if (methodName.equals("save") || methodName.equals("delete")) {
                throw new AssertionError("removeTask must not call " + methodName + "()");
            }
            throw new UnsupportedOperationException(methodName);
        });
    }

    private static TaskRepository taskRepository(AtomicReference<Task> savedTask) {
        return repositoryProxy(TaskRepository.class, invocation -> {
            if (invocation.method().getName().equals("save")) {
                savedTask.set((Task) invocation.arguments()[0]);
                return savedTask.get();
            }
            throw new UnsupportedOperationException(invocation.method().getName());
        });
    }

    private static TaskRepository unusedTaskRepository() {
        return repositoryProxy(TaskRepository.class, invocation -> {
            throw new UnsupportedOperationException(invocation.method().getName());
        });
    }

    private static UserRepository userRepository(User user) {
        return repositoryProxy(UserRepository.class, invocation -> {
            String methodName = invocation.method().getName();
            if (methodName.equals("findById")) {
                UUID userId = (UUID) invocation.arguments()[0];
                return user.getId().equals(userId)
                        ? Optional.of(user)
                        : Optional.empty();
            }
            throw new UnsupportedOperationException(methodName);
        });
    }

    private static <T> T repositoryProxy(
            Class<T> repositoryType,
            RepositoryInvocationHandler handler
    ) {
        InvocationHandler invocationHandler = (proxy, method, arguments) -> {
            if (method.getDeclaringClass() == Object.class) {
                return method.invoke(handler, arguments);
            }
            return handler.invoke(new RepositoryInvocation(method, arguments));
        };

        return repositoryType.cast(Proxy.newProxyInstance(
                repositoryType.getClassLoader(),
                new Class<?>[]{repositoryType},
                invocationHandler
        ));
    }

    @FunctionalInterface
    private interface RepositoryInvocationHandler {
        Object invoke(RepositoryInvocation invocation) throws Throwable;
    }

    private record RepositoryInvocation(Method method, Object[] arguments) {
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

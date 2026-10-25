package org.example.repository;

import static org.example.testsupport.UserTestSupport.testUser;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityTransaction;
import org.example.domain.Project;
import org.example.domain.Task;
import org.example.domain.TaskStatus;
import org.example.domain.User;
import org.example.testsupport.HibernateTestSupport;
import org.hibernate.Hibernate;
import org.hibernate.SessionFactory;
import org.junit.jupiter.api.Test;
import org.springframework.data.jpa.repository.support.JpaRepositoryFactory;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TaskRepositoryTest {
    @Test
    void findByAssigneeReturnsOnlyTasksAssignedToUser() {
        User owner = testUser("Alice", "alice@example.com");
        User firstAssignee = testUser("Kate", "kate@example.com");
        User secondAssignee = testUser("John", "john@example.com");
        Project project = owner.createProject("Repository project");

        Task firstTask = project.addTask("Assigned to Kate 1", "");
        firstTask.assignTo(firstAssignee);
        Task secondTask = project.addTask("Assigned to Kate 2", "");
        secondTask.assignTo(firstAssignee);
        Task thirdTask = project.addTask("Assigned to John", "");
        thirdTask.assignTo(secondAssignee);

        try (SessionFactory sessionFactory = HibernateTestSupport.sessionFactory()) {
            try (EntityManager entityManager = sessionFactory.createEntityManager()) {
                EntityTransaction transaction = entityManager.getTransaction();
                transaction.begin();
                entityManager.persist(owner);
                entityManager.persist(firstAssignee);
                entityManager.persist(secondAssignee);
                entityManager.persist(project);
                transaction.commit();

                TaskRepository taskRepository = new JpaRepositoryFactory(entityManager)
                        .getRepository(TaskRepository.class);

                List<Task> tasks = taskRepository.findByAssignee(firstAssignee);

                assertEquals(2, tasks.size());
                assertEquals(
                        List.of(firstTask.getTitle(), secondTask.getTitle()),
                        tasks.stream()
                                .map(Task::getTitle)
                                .sorted()
                                .toList()
                );
            }
        }
    }

    @Test
    void findByStatusReturnsOnlyTasksWithRequestedStatus() {
        User owner = testUser("Alice", "alice@example.com");
        User firstAssignee = testUser("Kate", "kate@example.com");
        User secondAssignee = testUser("John", "john@example.com");
        Project project = owner.createProject("Repository project");

        Task firstTodoTask = project.addTask("TODO task 1", "");
        firstTodoTask.assignTo(firstAssignee);
        Task secondTodoTask = project.addTask("TODO task 2", "");
        secondTodoTask.assignTo(secondAssignee);
        Task inProgressTask = project.addTask("IN_PROGRESS task", "");
        inProgressTask.assignTo(firstAssignee);
        inProgressTask.startProgress();
        Task doneTask = project.addTask("DONE task", "");
        doneTask.assignTo(secondAssignee);
        doneTask.startProgress();
        doneTask.complete();

        try (SessionFactory sessionFactory = HibernateTestSupport.sessionFactory()) {
            try (EntityManager entityManager = sessionFactory.createEntityManager()) {
                EntityTransaction transaction = entityManager.getTransaction();
                transaction.begin();
                entityManager.persist(owner);
                entityManager.persist(firstAssignee);
                entityManager.persist(secondAssignee);
                entityManager.persist(project);
                transaction.commit();

                TaskRepository taskRepository = new JpaRepositoryFactory(entityManager)
                        .getRepository(TaskRepository.class);

                List<Task> tasks = taskRepository.findByStatus(TaskStatus.TODO);

                assertEquals(2, tasks.size());
                assertEquals(
                        List.of(firstTodoTask.getTitle(), secondTodoTask.getTitle()),
                        tasks.stream()
                                .map(Task::getTitle)
                                .sorted()
                                .toList()
                );
                for (Task task : tasks) {
                    assertNotNull(task.getProject());
                    assertTrue(Hibernate.isInitialized(task.getProject()));
                    assertEquals(project.getId(), task.getProject().getId());

                    assertNotNull(task.getAssignee());
                    assertTrue(Hibernate.isInitialized(task.getAssignee()));
                }
            }
        }
    }

    @Test
    void findTasksByProjectOwnerReturnsOnlyTasksFromOwnersProjects() {
        User firstOwner = testUser("Alice", "alice@example.com");
        Project firstProject = firstOwner.createProject("Alice project");
        Task firstTask = firstProject.addTask("Alice task 1", "");
        Task secondTask = firstProject.addTask("Alice task 2", "");

        User secondOwner = testUser("Bob", "bob@example.com");
        Project secondProject = secondOwner.createProject("Bob project");
        secondProject.addTask("Bob task", "");

        try (SessionFactory sessionFactory = HibernateTestSupport.sessionFactory()) {
            try (EntityManager entityManager = sessionFactory.createEntityManager()) {
                EntityTransaction transaction = entityManager.getTransaction();
                transaction.begin();
                entityManager.persist(firstOwner);
                entityManager.persist(secondOwner);
                entityManager.persist(firstProject);
                entityManager.persist(secondProject);
                transaction.commit();

                TaskRepository taskRepository = new JpaRepositoryFactory(entityManager)
                        .getRepository(TaskRepository.class);

                List<Task> tasks = taskRepository.findTasksByProjectOwner(firstOwner.getId());

                assertEquals(2, tasks.size());
                assertEquals(
                        List.of(firstTask.getTitle(), secondTask.getTitle()),
                        tasks.stream()
                                .map(Task::getTitle)
                                .sorted()
                                .toList()
                );
            }
        }
    }

    @Test
    void findTodoTasksByProjectOwnerReturnsOnlyTodoTasksFromOwnersProjects() {
        User firstOwner = testUser("Alice", "alice@example.com");
        Project firstProject = firstOwner.createProject("Alice project");
        Task todoTask = firstProject.addTask("Alice TODO task", "");
        Task inProgressTask = firstProject.addTask("Alice IN_PROGRESS task", "");
        inProgressTask.startProgress();

        User secondOwner = testUser("Bob", "bob@example.com");
        Project secondProject = secondOwner.createProject("Bob project");
        secondProject.addTask("Bob TODO task", "");

        try (SessionFactory sessionFactory = HibernateTestSupport.sessionFactory()) {
            try (EntityManager entityManager = sessionFactory.createEntityManager()) {
                EntityTransaction transaction = entityManager.getTransaction();
                transaction.begin();
                entityManager.persist(firstOwner);
                entityManager.persist(secondOwner);
                entityManager.persist(firstProject);
                entityManager.persist(secondProject);
                transaction.commit();

                TaskRepository taskRepository = new JpaRepositoryFactory(entityManager)
                        .getRepository(TaskRepository.class);

                List<Task> tasks = taskRepository.findTodoTasksByProjectOwner(
                        firstOwner.getId(),
                        TaskStatus.TODO
                );

                assertEquals(1, tasks.size());
                assertEquals(todoTask.getTitle(), tasks.getFirst().getTitle());
                assertEquals(TaskStatus.TODO, tasks.getFirst().getStatus());
            }
        }
    }

    @Test
    void findByProjectIdWithProjectAndAssigneeReturnsOnlyProjectTasks() {
        User owner = testUser("Alice", "alice@example.com");
        User assignee = testUser("Kate", "kate@example.com");
        Project project = owner.createProject("Alice project");
        Task secondTask = project.addTask("Second task", "");
        secondTask.assignTo(assignee);
        Task firstTask = project.addTask("First task", "");
        firstTask.assignTo(assignee);

        User otherOwner = testUser("Bob", "bob@example.com");
        Project otherProject = otherOwner.createProject("Bob project");
        otherProject.addTask("Other task", "");

        try (SessionFactory sessionFactory = HibernateTestSupport.sessionFactory()) {
            try (EntityManager entityManager = sessionFactory.createEntityManager()) {
                EntityTransaction transaction = entityManager.getTransaction();
                transaction.begin();
                entityManager.persist(owner);
                entityManager.persist(assignee);
                entityManager.persist(otherOwner);
                entityManager.persist(project);
                entityManager.persist(otherProject);
                transaction.commit();

                TaskRepository taskRepository = new JpaRepositoryFactory(entityManager)
                        .getRepository(TaskRepository.class);

                List<Task> tasks = taskRepository.findByProjectIdWithProjectAndAssignee(project.getId());

                assertEquals(2, tasks.size());
                assertEquals(
                        List.of(firstTask.getTitle(), secondTask.getTitle()),
                        tasks.stream()
                                .map(Task::getTitle)
                                .toList()
                );

                for (Task task : tasks) {
                    assertTrue(Hibernate.isInitialized(task.getProject()));
                    assertEquals(project.getId(), task.getProject().getId());

                    assertNotNull(task.getAssignee());
                    assertTrue(Hibernate.isInitialized(task.getAssignee()));
                    assertEquals(assignee.getId(), task.getAssignee().getId());
                }
            }
        }
    }

}

package org.example.repository;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityTransaction;
import org.example.domain.Project;
import org.example.domain.Task;
import org.example.domain.TaskStatus;
import org.example.domain.User;
import org.hibernate.SessionFactory;
import org.hibernate.cfg.Configuration;
import org.junit.jupiter.api.Test;
import org.springframework.data.jpa.repository.support.JpaRepositoryFactory;

import java.util.List;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TaskRepositoryTest {
    @Test
    void findTasksByProjectOwnerReturnsOnlyTasksFromOwnersProjects() {
        User firstOwner = new User("Alice", "alice@example.com");
        Project firstProject = firstOwner.createProject("Alice project");
        Task firstTask = firstProject.addTask("Alice task 1", "");
        Task secondTask = firstProject.addTask("Alice task 2", "");

        User secondOwner = new User("Bob", "bob@example.com");
        Project secondProject = secondOwner.createProject("Bob project");
        secondProject.addTask("Bob task", "");

        try (SessionFactory sessionFactory = sessionFactory()) {
            EntityManager entityManager = sessionFactory.createEntityManager();
            try {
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
            } finally {
                entityManager.close();
            }
        }
    }

    @Test
    void findTodoTasksByProjectOwnerReturnsOnlyTodoTasksFromOwnersProjects() {
        User firstOwner = new User("Alice", "alice@example.com");
        Project firstProject = firstOwner.createProject("Alice project");
        Task todoTask = firstProject.addTask("Alice TODO task", "");
        Task inProgressTask = firstProject.addTask("Alice IN_PROGRESS task", "");
        inProgressTask.startProgress();

        User secondOwner = new User("Bob", "bob@example.com");
        Project secondProject = secondOwner.createProject("Bob project");
        secondProject.addTask("Bob TODO task", "");

        try (SessionFactory sessionFactory = sessionFactory()) {
            EntityManager entityManager = sessionFactory.createEntityManager();
            try {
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
            } finally {
                entityManager.close();
            }
        }
    }

    private static SessionFactory sessionFactory() {
        Properties settings = new Properties();
        settings.put("hibernate.connection.driver_class", "org.h2.Driver");
        settings.put("hibernate.connection.url", "jdbc:h2:mem:repositorydb;DB_CLOSE_DELAY=-1");
        settings.put("hibernate.connection.username", "sa");
        settings.put("hibernate.connection.password", "");
        settings.put("hibernate.hbm2ddl.auto", "create-drop");
        settings.put("hibernate.show_sql", "false");

        Configuration configuration = new Configuration();
        configuration.addAnnotatedClass(User.class);
        configuration.addAnnotatedClass(Project.class);
        configuration.addAnnotatedClass(Task.class);
        configuration.setProperties(settings);

        return configuration.buildSessionFactory();
    }
}

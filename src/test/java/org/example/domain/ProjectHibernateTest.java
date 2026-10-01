package org.example.domain;

import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.Transaction;
import org.hibernate.cfg.Configuration;
import org.junit.jupiter.api.Test;

import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class ProjectHibernateTest {
    @Test
    void projectCanBePersistedWithTasks() {
        User owner = new User("Alice", "alice@example.com");
        Project project = owner.createProject("Hibernate project");

        Task todoTask = project.addTask("Map Project entity", "Add Hibernate annotations");
        Task inProgressTask = project.addTask("Check cascade", "Persist tasks with project");
        inProgressTask.startProgress();

        try (SessionFactory sessionFactory = sessionFactory()) {
            try (Session session = sessionFactory.openSession()) {
                Transaction transaction = session.beginTransaction();
                session.persist(owner);
                session.persist(project);
                transaction.commit();
            }

            try (Session session = sessionFactory.openSession()) {
                Project savedProject = session.find(Project.class, project.getId());

                assertNotNull(savedProject);
                assertEquals(project.getId(), savedProject.getId());
                assertEquals("Hibernate project", savedProject.getName());
                assertEquals(owner.getId(), savedProject.getOwner().getId());
                assertEquals(2, savedProject.getTasks().size());
                assertEquals(
                        TaskStatus.TODO,
                        savedProject.getTasks().stream()
                                .filter(task -> task.getTitle().equals(todoTask.getTitle()))
                                .findFirst()
                                .orElseThrow()
                                .getStatus()
                );
                assertEquals(
                        TaskStatus.IN_PROGRESS,
                        savedProject.getTasks().stream()
                                .filter(task -> task.getTitle().equals(inProgressTask.getTitle()))
                                .findFirst()
                                .orElseThrow()
                                .getStatus()
                );
            }
        }
    }

    private static SessionFactory sessionFactory() {
        Properties settings = new Properties();
        settings.put("hibernate.connection.driver_class", "org.h2.Driver");
        settings.put("hibernate.connection.url", "jdbc:h2:mem:projectdb;DB_CLOSE_DELAY=-1");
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

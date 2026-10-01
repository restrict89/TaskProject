package org.example.domain;

import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.Transaction;
import org.hibernate.cfg.Configuration;
import org.junit.jupiter.api.Test;

import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class TaskHibernateTest {
    @Test
    void taskCanBePersistedWithHibernate() {
        User owner = new User("Alice", "alice@example.com");
        User assignee = new User("Bob", "bob@example.com");
        Project project = owner.createProject("Hibernate demo");
        Task task = project.addTask("Persist task", "Check Hibernate mapping");
        task.assignTo(assignee);
        task.startProgress();

        try (SessionFactory sessionFactory = sessionFactory()) {
            try (Session session = sessionFactory.openSession()) {
                Transaction transaction = session.beginTransaction();
                session.persist(owner);
                session.persist(assignee);
                session.persist(project);
                transaction.commit();
            }

            try (Session session = sessionFactory.openSession()) {
                Task savedTask = session.find(Task.class, task.getId());

                assertNotNull(savedTask);
                assertEquals(task.getId(), savedTask.getId());
                assertEquals("Persist task", savedTask.getTitle());
                assertEquals("Check Hibernate mapping", savedTask.getDescription());
                assertEquals(TaskStatus.IN_PROGRESS, savedTask.getStatus());
                assertEquals(project.getId(), savedTask.getProject().getId());
                assertEquals(assignee.getId(), savedTask.getAssignee().getId());
            }
        }
    }

    private static SessionFactory sessionFactory() {
        Properties settings = new Properties();
        settings.put("hibernate.connection.driver_class", "org.h2.Driver");
        settings.put("hibernate.connection.url", "jdbc:h2:mem:taskdb;DB_CLOSE_DELAY=-1");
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

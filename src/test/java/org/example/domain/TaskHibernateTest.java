package org.example.domain;

import static org.example.testsupport.UserTestSupport.testUser;

import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.Transaction;
import org.example.testsupport.HibernateTestSupport;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class TaskHibernateTest {
    @Test
    void taskCanBePersistedWithHibernate() {
        User owner = testUser("Alice", "alice@example.com");
        User assignee = testUser("Bob", "bob@example.com");
        Project project = owner.createProject("Hibernate demo");
        Task task = project.addTask("Persist task", "Check Hibernate mapping");
        task.assignTo(assignee);
        task.startProgress();

        try (SessionFactory sessionFactory = HibernateTestSupport.sessionFactory()) {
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

}

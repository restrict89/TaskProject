package org.example.domain;

import static org.example.testsupport.UserTestSupport.testUser;

import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.Transaction;
import org.example.testsupport.HibernateTestSupport;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class ProjectHibernateTest {
    @Test
    void projectCanBePersistedWithTasks() {
        User owner = testUser("Alice", "alice@example.com");
        Project project = owner.createProject("Hibernate project");

        Task todoTask = project.addTask("Map Project entity", "Add Hibernate annotations");
        Task inProgressTask = project.addTask("Check cascade", "Persist tasks with project");
        inProgressTask.startProgress();

        try (SessionFactory sessionFactory = HibernateTestSupport.sessionFactory()) {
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

}

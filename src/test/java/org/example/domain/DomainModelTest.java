package org.example.domain;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

class DomainModelTest {
    @Test
    void userOwnsProjectProjectContainsTaskAndUserIsAssignedToTask() {
        User user = new User("Alice", "alice@example.com");
        Project project = user.createProject("Task tracker");
        Task task = project.addTask("Create domain model", "Add core classes");

        assertSame(user, project.getOwner());
        assertEquals(1, project.getTasks().size());
        assertSame(project, task.getProject());
    }

    @Test
    void createdProjectReferencesItsOwner() {
        User user = new User("Alice", "alice@example.com");

        Project project = user.createProject("Task tracker");

        assertSame(user, project.getOwner());
    }

    @Test
    void newTaskIsAlwaysTodo() {
        User owner = new User("Alice", "alice@example.com");
        Task task = owner.createProject("Task tracker").addTask("Create domain model", "");

        assertEquals(TaskStatus.TODO, task.getStatus());
    }

    @Test
    void taskStatusChangesOnlyThroughAllowedWorkflow() {
        User owner = new User("Alice", "alice@example.com");
        Task task = owner.createProject("Task tracker").addTask("Create domain model", "");

        task.startProgress();
        task.complete();

        assertEquals(TaskStatus.DONE, task.getStatus());
    }

    @Test
    void taskCannotMoveDirectlyFromTodoToDone() {
        User owner = new User("Alice", "alice@example.com");
        Task task = owner.createProject("Task tracker").addTask("Create domain model", "");

        assertThrows(IllegalStateException.class, task::complete);
        assertEquals(TaskStatus.TODO, task.getStatus());
    }

    @Test
    void requiredTextFieldsCannotBeEmpty() {
        User user = new User("Alice", "alice@example.com");
        Project project = user.createProject("Task tracker");

        assertThrows(IllegalArgumentException.class, () -> new User("Alice", " "));
        assertThrows(IllegalArgumentException.class, () -> user.createProject(""));
        assertThrows(IllegalArgumentException.class, () -> project.addTask(null, ""));
    }

    @Test
    void requiredTextFieldsAreTrimmed() {
        User user = new User("  Alice  ", "  alice@example.com  ");
        Project project = user.createProject("  Task tracker  ");
        Task task = project.addTask("  Create domain model  ", "");

        assertEquals("Alice", user.getName());
        assertEquals("alice@example.com", user.getEmail());
        assertEquals("Task tracker", project.getName());
        assertEquals("Create domain model", task.getTitle());
    }
}

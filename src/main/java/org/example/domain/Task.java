package org.example.domain;

import jakarta.persistence.*;

import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "tasks")
public class Task {
    @Id
    private UUID id;

    @Column(nullable = false)
    private String title;

    private String description;

    @Enumerated(EnumType.STRING)
    private TaskStatus status;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "project_id", nullable = false)
    private Project project;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assignee_id")
    private User assignee;

    protected Task() {
        // Required by Hibernate.
    }

    Task(String title, String description, Project project) {
        this(UUID.randomUUID(), title, description, project);
    }

    Task(UUID id, String title, String description, Project project) {
        this.id = Objects.requireNonNull(id, "id");
        this.title = requireText(title, "title");
        this.description = Objects.requireNonNullElse(description, "");
        this.project = Objects.requireNonNull(project, "project");
        this.status = TaskStatus.TODO;
    }

    public UUID getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
    }

    public TaskStatus getStatus() {
        return status;
    }

    public Project getProject() {
        return project;
    }

    public User getAssignee() {
        return assignee;
    }

    public void startProgress() {
        if (status != TaskStatus.TODO) {
            throw new IllegalStateException(
                    "Cannot start task with status " + status
            );
        }
        status = TaskStatus.IN_PROGRESS;
    }

    public void complete() {
        if (status != TaskStatus.IN_PROGRESS) {
            throw new IllegalStateException(
                    "Cannot complete task with status " + status
            );
        }
        status = TaskStatus.DONE;
    }

    private void changeStatus(TaskStatus nextStatus) {
        TaskStatus requiredStatus = Objects.requireNonNull(nextStatus, "nextStatus");
        if (status == requiredStatus) {
            return;
        }
        if (status == TaskStatus.TODO && requiredStatus == TaskStatus.IN_PROGRESS) {
            status = requiredStatus;
            return;
        }
        if (status == TaskStatus.IN_PROGRESS && requiredStatus == TaskStatus.DONE) {
            status = requiredStatus;
            return;
        }
        throw new IllegalStateException("Cannot change task status from " + status + " to " + requiredStatus);
    }

    public void assignTo(User assignee) {
        this.assignee = Objects.requireNonNull(assignee, "assignee");
    }

    private static String requireText(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(fieldName + " must not be empty");
        }
        return value.trim();
    }
}

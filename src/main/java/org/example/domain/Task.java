package org.example.domain;

import jakarta.persistence.*;
import org.example.domain.state.TaskState;
import org.example.domain.state.TaskStateResolver;

import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "tasks")
public class Task {
    private static final TaskStateResolver STATE_RESOLVER =
            new TaskStateResolver();

    @Id
    private UUID id;

    @Column(nullable = false)
    private String title;

    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TaskStatus status;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "project_id", nullable = false)
    private Project project;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assignee_id")
    private User assignee;

    @Version
    private long version;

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

    public void assignTo(User assignee) {
        this.assignee = Objects.requireNonNull(assignee, "assignee");
    }

    public void startProgress() {
        this.status = getTaskState().start();
    }

    public void pause() {
        this.status = getTaskState().pause();
    }

    public void resume() {
        this.status = getTaskState().resume();
    }

    public void complete() {
        this.status = getTaskState().complete();
    }

    public void cancel() {
        this.status = getTaskState().cancel();
    }

    public void reopen() {
        this.status = getTaskState().reopen();
    }

    private TaskState getTaskState() {
        return STATE_RESOLVER.resolve(status);
    }

    private static String requireText(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(fieldName + " must not be empty");
        }
        return value.trim();
    }
}

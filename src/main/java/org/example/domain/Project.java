package org.example.domain;

import jakarta.persistence.*;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "projects")
public class Project {
    @Id
    private UUID id;

    @Column(nullable = false)
    private String name;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "owner_id", nullable = false)
    private User owner;

    @OneToMany(mappedBy = "project", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Task> tasks = new ArrayList<>();

    protected Project() {
        // Required by Hibernate.
    }

    Project(String name, User owner) {
        this(UUID.randomUUID(), name, owner);
    }

    Project(UUID id, String name, User owner) {
        this.id = Objects.requireNonNull(id, "id");
        this.name = requireText(name, "name");
        this.owner = Objects.requireNonNull(owner, "owner");
    }

    public UUID getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public void rename(String name) {
        this.name = requireText(name, "name");
    }

    public User getOwner() {
        return owner;
    }

    public List<Task> getTasks() {
        return Collections.unmodifiableList(tasks);
    }

    public Task addTask(String title, String description) {
        Task task = new Task(title, description, this);
        tasks.add(task);
        return task;
    }

    public void removeTask(Task task) {
        Objects.requireNonNull(task, "task");

        if (!tasks.remove(task)) {
            throw new IllegalArgumentException("Task does not belong to this project");
        }
    }

    private static String requireText(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(fieldName + " must not be empty");
        }
        return value.trim();
    }
}

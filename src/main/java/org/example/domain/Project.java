package org.example.domain;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

public class Project {
    private final UUID id;
    private final String name;
    private final User owner;
    private final List<Task> tasks = new ArrayList<>();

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

    private static String requireText(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(fieldName + " must not be empty");
        }
        return value.trim();
    }
}

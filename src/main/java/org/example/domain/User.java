package org.example.domain;

import java.util.Objects;
import java.util.UUID;

public class User {
    private final UUID id;
    private final String name;
    private final String email;

    public User(String name, String email) {
        this(UUID.randomUUID(), name, email);
    }

    public User(UUID id, String name, String email) {
        this.id = Objects.requireNonNull(id, "id");
        this.name = requireText(name, "name");
        this.email = requireText(email, "email");
    }

    public UUID getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getEmail() {
        return email;
    }

    public Project createProject(String name) {
        return new Project(name, this);
    }

    @Override
    public boolean equals(Object object) {
        if (this == object) {
            return true;
        }
        if (!(object instanceof User user)) {
            return false;
        }
        return id.equals(user.id);
    }

    @Override
    public int hashCode() {
        return id.hashCode();
    }

    private static String requireText(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(fieldName + " must not be empty");
        }
        return value.trim();
    }
}

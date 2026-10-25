package org.example.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "users")
public class User {
    @Id
    private UUID id;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false, unique = true)
    private String email;

    @Column(name = "password_hash", nullable = false)
    private String passwordHash;

    protected User() {
        // Required by Hibernate.
    }

    public User(String name, String email) {
        this(UUID.randomUUID(), name, email);
    }

    public User(UUID id, String name, String email) {
        this.id = Objects.requireNonNull(id, "id");
        this.name = requireText(name, "name");
        this.email = requireText(email, "email");
    }

    public User(String name, String email, String passwordHash) {
        this(UUID.randomUUID(), name, email, passwordHash);
    }

    public User(UUID id, String name, String email, String passwordHash) {
        this(id, name, email);
        this.passwordHash = requireText(passwordHash, "passwordHash");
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

    public String getPasswordHash() {
        return passwordHash;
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

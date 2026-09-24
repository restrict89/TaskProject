package org.example.domain;

import java.util.Objects;
import java.util.UUID;

public class MutableUser {
    private final UUID uid;
    private String email;

    public MutableUser(String email) {
        this(UUID.randomUUID(), email);
    }

    public MutableUser(UUID uid, String email) {
        this.uid = Objects.requireNonNull(uid, "uid");
        this.email = requireEmail(email);
    }

    public UUID getUid() {
        return uid;
    }

    public String getEmail() {
        return email;
    }

    public void changeEmail(String email) {
        this.email = requireEmail(email);
    }

    @Override
    public boolean equals(Object object) {
        if (this == object) {
            return true;
        }
        if (!(object instanceof MutableUser user)) {
            return false;
        }
        return uid.equals(user.uid);
    }

    @Override
    public int hashCode() {
        return uid.hashCode();
    }

    private static String requireEmail(String email) {
        if (email == null || email.isBlank()) {
            throw new IllegalArgumentException("email must not be empty");
        }
        return email.trim();
    }
}

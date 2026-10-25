package org.example.testsupport;

import org.example.domain.User;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.util.UUID;

public final class UserTestSupport {
    public static final String PASSWORD = "test-password";
    private static final String PASSWORD_HASH = new BCryptPasswordEncoder().encode(PASSWORD);

    private UserTestSupport() {
    }

    public static User testUser(String name, String email) {
        return new User(name, email, PASSWORD_HASH);
    }

    public static User testUser(UUID id, String name, String email) {
        return new User(id, name, email, PASSWORD_HASH);
    }
}

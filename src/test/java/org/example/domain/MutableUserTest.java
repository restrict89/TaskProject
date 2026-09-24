package org.example.domain;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

class MutableUserTest {
    @Test
    void usersAreEqualWhenUidsAreEqual() {
        UUID uid = UUID.randomUUID();

        MutableUser first = new MutableUser(uid, "anna@example.com");
        MutableUser second = new MutableUser(uid, "yana@example.com");

        assertEquals(first, second);
        assertEquals(first.hashCode(), second.hashCode());
    }

    @Test
    void usersAreNotEqualWhenUidsAreDifferentEvenIfEmailsAreEqual() {
        MutableUser first = new MutableUser("anna@example.com");
        MutableUser second = new MutableUser("anna@example.com");

        assertNotEquals(first, second);
    }

    @Test
    void changingEmailDoesNotChangeEquality() {
        UUID uid = UUID.randomUUID();

        MutableUser first = new MutableUser(uid, "anna@example.com");
        MutableUser second = new MutableUser(uid, "yana@example.com");

        second.changeEmail("new-yana@example.com");

        assertEquals(first, second);
    }

    @Test
    void changingEmailDoesNotChangeHashCode() {
        MutableUser first = new MutableUser("anna@example.com");
        int hashCode = first.hashCode();

        first.changeEmail("new-anna@example.com");

        assertEquals(hashCode, first.hashCode());
    }
}

package org.example.testsupport;

import jakarta.persistence.EntityManager;

public final class JpaTestSupport {
    private JpaTestSupport() {
    }

    public static void flushAndClear(EntityManager entityManager) {
        entityManager.flush();
        entityManager.clear();
    }
}

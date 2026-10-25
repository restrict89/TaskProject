package org.example.logging;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.slf4j.MDC;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class MdcTaskDecoratorTest {
    private final MdcTaskDecorator decorator = new MdcTaskDecorator();

    @AfterEach
    void clearMdc() {
        MDC.clear();
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void shouldCaptureCallerContextAndRestoreWorkerContext(boolean fail) {
        MDC.put("requestId", "caller");
        IllegalStateException failure = new IllegalStateException("Task failed");
        Runnable decorated = decorator.decorate(() -> {
            assertEquals(Map.of("requestId", "caller"), MDC.getCopyOfContextMap());
            MDC.put("task-local", "temporary");
            if (fail) {
                throw failure;
            }
        });
        MDC.clear();
        MDC.put("worker", "original");

        if (fail) {
            assertSame(failure, assertThrows(IllegalStateException.class, decorated::run));
        } else {
            decorated.run();
        }
        assertEquals(Map.of("worker", "original"), MDC.getCopyOfContextMap());
    }

    @Test
    void shouldClearWorkerContextWhenCallerHasNoContext() {
        MDC.clear();
        Runnable decorated = decorator.decorate(() -> assertNull(MDC.get("requestId")));
        MDC.put("requestId", "worker");
        decorated.run();
        assertEquals("worker", MDC.get("requestId"));
    }

    @Test
    void shouldNotLeakContextIntoNextTask() {
        MDC.put("requestId", "first-request");
        Runnable first = decorator.decorate(() -> assertEquals("first-request", MDC.get("requestId")));
        MDC.clear();
        Runnable second = decorator.decorate(() -> assertNull(MDC.get("requestId")));
        first.run();
        assertNull(MDC.get("requestId"));
        second.run();
        assertNull(MDC.get("requestId"));
    }
}

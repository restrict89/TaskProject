package org.example;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class MainTest {
    @Test
    void greetingReturnsMessage() {
        assertEquals("Hello, world!", Main.greeting());
    }
}

package org.example.logging;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.io.IOException;
import java.util.UUID;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class RequestIdFilterTest {
    private final RequestIdFilter filter = new RequestIdFilter();

    @AfterEach
    void clearMdc() {
        MDC.clear();
    }

    @Test
    void shouldUseClientRequestIdAndPreserveOtherMdcEntries() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();
        request.addHeader("X-Request-ID", "client-request-123");
        MDC.put("other", "value");

        filter.doFilter(request, response, (req, res) -> {
            assertEquals("client-request-123", MDC.get("requestId"));
            assertEquals("client-request-123", response.getHeader("X-Request-ID"));
        });

        assertEquals("client-request-123", response.getHeader("X-Request-ID"));
        assertNull(MDC.get("requestId"));
        assertEquals("value", MDC.get("other"));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "\t", "bad id", "bad\r\nvalue", "идентификатор", "id/value"})
    @MethodSource("oversizedRequestIds")
    void shouldGenerateUuidWhenHeaderIsMissingOrInvalid(String header) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();
        if (header != null) {
            request.addHeader("X-Request-ID", header);
        }

        filter.doFilter(request, response, (req, res) -> {
            String requestId = MDC.get("requestId");
            assertNotNull(requestId);
            assertEquals(requestId, UUID.fromString(requestId).toString());
            assertEquals(requestId, response.getHeader("X-Request-ID"));
        });

        assertNotNull(response.getHeader("X-Request-ID"));
        assertNull(MDC.get("requestId"));
    }

    static Stream<String> oversizedRequestIds() {
        return Stream.of("a".repeat(129));
    }

    @ParameterizedTest
    @ValueSource(strings = {"a", "Request_123.test-456"})
    @MethodSource("maximumLengthRequestIds")
    void shouldAcceptValidRequestId(String header) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();
        request.addHeader("X-Request-ID", header);

        filter.doFilter(request, response, (req, res) -> assertEquals(header, MDC.get("requestId")));

        assertEquals(header, response.getHeader("X-Request-ID"));
        assertNull(MDC.get("requestId"));
    }

    static Stream<String> maximumLengthRequestIds() {
        return Stream.of("a".repeat(128));
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void shouldRestorePreviousRequestIdEvenWhenChainThrows(boolean fail) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();
        request.addHeader("X-Request-ID", "inner-request");
        MDC.put("requestId", "outer-request");
        IOException failure = new IOException("Chain failed");
        jakarta.servlet.FilterChain chain = (req, res) -> {
            assertEquals("inner-request", MDC.get("requestId"));
            if (fail) {
                throw failure;
            }
        };

        if (fail) {
            assertSame(failure, assertThrows(IOException.class, () -> filter.doFilter(request, response, chain)));
        } else {
            filter.doFilter(request, response, chain);
        }

        assertEquals("outer-request", MDC.get("requestId"));
        assertEquals("inner-request", response.getHeader("X-Request-ID"));
    }

    @Test
    void shouldClearRequestIdWhenFilterChainThrows() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();
        IOException failure = new IOException("Chain failed");

        IOException thrown = assertThrows(IOException.class, () ->
                filter.doFilter(request, response, (req, res) -> {
                    assertNotNull(MDC.get("requestId"));
                    throw failure;
                }));

        assertSame(failure, thrown);
        assertNull(MDC.get("requestId"));
    }
}

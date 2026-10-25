package org.example.logging;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.io.IOException;
import java.util.Map;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

class RequestLoggingTest {
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void logsRequestWithMdcStatusAndDurationBeforeRestoringContext(boolean fail) throws Exception {
        Logger logger = (Logger) LoggerFactory.getLogger(RequestIdFilter.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>() {
            @Override
            protected void append(ILoggingEvent event) {
                event.prepareForDeferredProcessing();
                super.append(event);
            }
        };
        appender.start();
        logger.addAppender(appender);
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/projects");
        request.setQueryString("secret=not-for-logs");
        request.addHeader("X-Request-ID", "http-request");
        MockHttpServletResponse response = new MockHttpServletResponse();
        RequestIdFilter filter = new RequestIdFilter();
        MDC.put("requestId", "outer");
        try {
            if (fail) {
                assertThrows(IOException.class, () -> filter.doFilter(request, response, (req, res) -> {
                    throw new IOException("Failed");
                }));
            } else {
                filter.doFilter(request, response, (req, res) -> response.setStatus(204));
            }
            assertEquals(1, appender.list.size());
            ILoggingEvent event = appender.list.getFirst();
            assertEquals("http-request", event.getMDCPropertyMap().get("requestId"));
            Map<String, Object> fields = event.getKeyValuePairs().stream()
                    .collect(Collectors.toMap(pair -> pair.key, pair -> pair.value));
            assertEquals("GET", fields.get("http.request.method"));
            assertEquals("/api/projects", fields.get("url.path"));
            assertEquals(fail ? 500 : 204, fields.get("http.response.status_code"));
            assertEquals(fail, fields.get("request.failed"));
            assertTrue((Long) fields.get("event.duration") >= 0);
            assertEquals("outer", MDC.get("requestId"));
        } finally {
            MDC.clear();
            logger.detachAppender(appender);
            appender.stop();
        }
    }
}

package org.example.testsupport;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

public final class JsonTestHelper {
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    private JsonTestHelper() {
    }

    public static <T> T readPayload(String payload, Class<T> payloadType) {
        try {
            return OBJECT_MAPPER.readValue(payload, payloadType);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException(exception);
        }
    }
}

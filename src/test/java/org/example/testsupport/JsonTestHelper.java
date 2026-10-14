package org.example.testsupport;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.json.JsonMapper;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;

public final class JsonTestHelper {
    private static final ObjectMapper OBJECT_MAPPER = JsonMapper.builder()
            .findAndAddModules()
            .build();

    private JsonTestHelper() {
    }

    public static <T> T readPayload(String payload, Class<T> payloadType) {
        try {
            return OBJECT_MAPPER.readValue(payload, payloadType);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException(exception);
        }
    }

    public static JsonNode readJson(String path) {
        try (var inputStream = new ClassPathResource(path).getInputStream()) {
            return OBJECT_MAPPER.readTree(inputStream);
        } catch (IOException exception) {
            throw new IllegalStateException(
                    "Failed to read JSON resource: " + path,
                    exception
            );
        }
    }

    public static JsonNode parseJson(String json) {
        try {
            return OBJECT_MAPPER.readTree(json);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException(
                    "Failed to parse JSON",
                    exception
            );
        }
    }

    public static String toJson(JsonNode request) {
        try {
            return OBJECT_MAPPER.writeValueAsString(request);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException(
                    "Failed to serialize JsonNode to JSON",
                    exception
            );
        }
    }
}

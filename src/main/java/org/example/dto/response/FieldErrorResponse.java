package org.example.dto.response;

public record FieldErrorResponse(
        String field,
        String message
) {
}

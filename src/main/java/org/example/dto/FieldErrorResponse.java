package org.example.dto;

public record FieldErrorResponse(
        String field,
        String message
) {
}

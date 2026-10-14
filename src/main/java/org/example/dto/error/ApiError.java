package org.example.dto.error;

import org.example.dto.response.FieldErrorResponse;

import java.time.Instant;
import java.util.List;

public record ApiError(
        int status,
        String message,
        Instant timestamp,
        List<FieldErrorResponse> errors
) {
    public ApiError(
            int status,
            String message,
            Instant timestamp
    ) {
        this(status, message, timestamp, List.of());
    }
}

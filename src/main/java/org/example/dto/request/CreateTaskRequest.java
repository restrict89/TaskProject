package org.example.dto.request;

import jakarta.validation.constraints.NotBlank;

public record CreateTaskRequest(
        @NotBlank(message = "must not be blank") String title,
        String description
) {
}

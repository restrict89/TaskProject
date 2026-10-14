package org.example.dto.request;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record AssignTaskRequest(@NotNull(message = "must not be null") UUID userId) {
}

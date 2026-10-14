package org.example.dto.response;

import org.example.domain.TaskStatus;

import java.util.UUID;

public record TaskResponse(
        UUID id,
        String title,
        String description,
        TaskStatus status,
        UUID projectId,
        UUID assigneeId
) {
}

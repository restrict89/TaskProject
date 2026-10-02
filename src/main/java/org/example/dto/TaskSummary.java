package org.example.dto;

import org.example.domain.TaskStatus;

public record TaskSummary(
        String title,
        TaskStatus status,
        String projectName,
        String assigneeName
) {
}

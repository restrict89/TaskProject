package org.example.infrastructure.export.dto;

import org.example.domain.TaskStatus;
import org.example.domain.Task;

import java.util.UUID;
import java.util.Objects;

public record TaskExportDto(UUID id, String title, TaskStatus status) {
    public static TaskExportDto fromTask(Task task) {
        Objects.requireNonNull(task, "task");
        return new TaskExportDto(task.getId(), task.getTitle(), task.getStatus());
    }
}

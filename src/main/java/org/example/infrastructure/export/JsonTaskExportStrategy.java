package org.example.infrastructure.export;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.example.application.export.ExportFormat;
import org.example.application.export.TaskExportStrategy;
import org.example.domain.Task;
import org.example.infrastructure.export.dto.TaskExportDto;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Objects;

@Component
public class JsonTaskExportStrategy implements TaskExportStrategy {
    private final ObjectMapper objectMapper;

    public JsonTaskExportStrategy(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public ExportFormat format() {
        return ExportFormat.JSON;
    }

    @Override
    public byte[] export(List<Task> tasks) {
        Objects.requireNonNull(tasks, "tasks");
        List<TaskExportDto> dtos = tasks.stream().map(TaskExportDto::fromTask).toList();
        try {
            return objectMapper.writeValueAsBytes(dtos);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Failed to export tasks as JSON", exception);
        }
    }
}

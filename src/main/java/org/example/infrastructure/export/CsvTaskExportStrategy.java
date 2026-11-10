package org.example.infrastructure.export;

import org.example.application.export.ExportFormat;
import org.example.application.export.TaskExportStrategy;
import org.example.domain.Task;
import org.example.infrastructure.export.dto.TaskExportDto;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Objects;
import java.nio.charset.StandardCharsets;

@Component
public class CsvTaskExportStrategy implements TaskExportStrategy {
    @Override
    public ExportFormat format() {
        return ExportFormat.CSV;
    }

    @Override
    public byte[] export(List<Task> tasks) {
        Objects.requireNonNull(tasks, "tasks");
        StringBuilder csv = new StringBuilder("id,title,status\r\n");
        for (Task task : tasks) {
            TaskExportDto dto = TaskExportDto.fromTask(task);
            csv.append(dto.id()).append(',')
                    .append(escape(dto.title())).append(',')
                    .append(dto.status().name()).append("\r\n");
        }
        return csv.toString().getBytes(StandardCharsets.UTF_8);
    }

    private static String escape(String value) {
        if (value.contains(",") || value.contains("\"") || value.contains("\r") || value.contains("\n")) {
            return "\"" + value.replace("\"", "\"\"") + "\"";
        }
        return value;
    }
}

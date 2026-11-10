package org.example.application.export;

import org.example.domain.Task;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class TaskExportService {

    private final Map<ExportFormat, TaskExportStrategy> strategies;

    public TaskExportService(List<TaskExportStrategy> strategies) {
        this.strategies = Collections.unmodifiableMap(
                strategies.stream()
                        .collect(Collectors.toMap(
                                TaskExportStrategy::format,
                                Function.identity(),
                                (a, b) -> {
                                    throw new IllegalStateException(
                                            "Duplicate export strategy"
                                    );
                                },
                                () -> new EnumMap<>(ExportFormat.class)
                        ))
        );
    }

    public byte[] export(
            ExportFormat format,
            List<Task> tasks
    ) {
        Objects.requireNonNull(format, "format");

        TaskExportStrategy strategy =
                strategies.get(format);

        if (strategy == null) {
            throw new IllegalArgumentException(
                    "Unsupported export format: " + format
            );
        }

        return strategy.export(tasks);
    }
}

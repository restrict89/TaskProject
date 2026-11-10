package org.example.application.export;

import org.example.domain.Task;

import java.util.List;

public interface TaskExportStrategy {

    ExportFormat format();

    byte[] export(List<Task> tasks);
}

package org.example.application;

import org.example.domain.TaskPriority;
import org.example.domain.TaskTemplate;

import java.util.List;

public class BackendTaskTemplateFactory implements  TaskTemplateFactory {
    @Override
    public TaskTemplate createBugFixTemplate() {
        return new TaskTemplate("Bug Fix", TaskPriority.HIGH,  List.of("backend", "bug"));
    }

    @Override
    public TaskTemplate createFeatureTemplate() {
        return new TaskTemplate("Feature", TaskPriority.MEDIUM,  List.of("backend", "feature"));
    }
}

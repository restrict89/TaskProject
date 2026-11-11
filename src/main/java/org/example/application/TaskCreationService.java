package org.example.application;

import org.springframework.stereotype.Service;
import org.example.domain.SimpleTask;
import org.example.domain.TaskTemplate;

import java.util.Objects;

@Service
public class TaskCreationService {
    private final TaskTemplateFactory factory;

    public TaskCreationService(TaskTemplateFactory factory) {
        this.factory = Objects.requireNonNull(factory, "factory");
    }

    public SimpleTask createBugFixTask() {
        return createTask(factory.createBugFixTemplate());
    }

    public SimpleTask createFeatureTask() {
        return createTask(factory.createFeatureTemplate());
    }

    private SimpleTask createTask(TaskTemplate template) {
        TaskTemplate copy = template.copy();
        return SimpleTask.builder()
                .title(copy.getTitle())
                .priority(copy.getPriority())
                .tags(copy.getTags())
                .build();
    }
}

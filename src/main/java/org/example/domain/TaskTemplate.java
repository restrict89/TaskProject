package org.example.domain;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public class TaskTemplate {

    private final String title;
    private final TaskPriority priority;
    private final List<String> tags;

    public TaskTemplate(
            String title,
            TaskPriority priority,
            List<String> tags
    ) {
        this.title = Objects.requireNonNull(title);
        this.priority = Objects.requireNonNull(priority);
        this.tags = new ArrayList<>(Objects.requireNonNull(tags));
    }

    public TaskTemplate copy() {
        return new TaskTemplate(title, priority, tags);
    }

    public String getTitle() {
        return title;
    }

    public TaskPriority getPriority() {
        return priority;
    }

    public List<String> getTags() {
        return List.copyOf(tags);
    }
}

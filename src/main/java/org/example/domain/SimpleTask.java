package org.example.domain;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

public class SimpleTask {
    private final UUID id;
    private final String title;
    private final TaskPriority priority;
    private final List<String> tags;
    private final TaskStatus status;

    private SimpleTask(Builder builder) {
        if (builder.title == null || builder.title.isBlank()) {
            throw new IllegalArgumentException("title must not be blank");
        }
        this.priority = Objects.requireNonNull(builder.priority, "priority");
        this.title = builder.title;
        this.id = UUID.randomUUID();
        this.status = TaskStatus.TODO;
        this.tags = Collections.unmodifiableList(new ArrayList<>(builder.tags));
    }

    public static Builder builder() {
        return new Builder();
    }

    public UUID getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public TaskPriority getPriority() {
        return priority;
    }

    public List<String> getTags() {
        return tags;
    }

    public TaskStatus getStatus() {
        return status;
    }

    public static final class Builder {
        private String title;
        private TaskPriority priority;
        private List<String> tags = List.of();

        private Builder() {
        }

        public Builder title(String title) {
            if (title == null || title.isBlank()) {
                throw new IllegalArgumentException(
                        "title must not be blank"
                );
            }
            this.title = title;
            return this;
        }

        public Builder priority(TaskPriority priority) {
            this.priority = priority;
            return this;
        }

        public Builder tags(List<String> tags) {
            this.tags = new ArrayList<>(Objects.requireNonNull(tags, "tags"));
            return this;
        }

        public SimpleTask build() {
            return new SimpleTask(this);
        }
    }
}

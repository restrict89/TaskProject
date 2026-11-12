package org.example.domain.workitem;

import java.util.UUID;

public class TaskWorkItem implements WorkItem {
    private final UUID id;
    private final int hours;

    public TaskWorkItem(int hours) {
        if (hours < 0) {
            throw new IllegalArgumentException(
                    "Hours must not be negative"
            );
        }
        this.id = UUID.randomUUID();
        this.hours = hours;
    }

    @Override
    public UUID getId() {
        return id;
    }

    @Override
    public int estimatedHours() {
        return hours;
    }
}

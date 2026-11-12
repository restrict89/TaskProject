package org.example.domain.workitem;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

public class EpicWorkItem implements WorkItem {
    private final UUID id;
    private final List<WorkItem> children = new ArrayList<>();

    public EpicWorkItem() {
        this.id = UUID.randomUUID();
    }

    @Override
    public UUID getId() {
        return id;
    }

    @Override
    public int estimatedHours() {
        return children.stream()
                .mapToInt(WorkItem::estimatedHours)
                .sum();
    }

    public void add(WorkItem item) {
        Objects.requireNonNull(item, "item is null");

        if (item instanceof EpicWorkItem epic
                && epic.contains(this)) {
            throw new IllegalArgumentException("Cycle detected");
        }

        children.add(item);
    }

    private boolean contains(WorkItem target) {
        if (this == target) {
            return true;
        }

        for (WorkItem child : children) {
            if (child == target) {
                return true;
            }

            if (child instanceof EpicWorkItem epic
                    && epic.contains(target)) {
                return true;
            }
        }

        return false;
    }
}

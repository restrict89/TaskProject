package org.example.application.workitem;

import java.util.Objects;
import java.util.UUID;

public class WorkItemFacade {
    private final WorkItemReader workItemReader;

    public WorkItemFacade(WorkItemReader workItemReader) {
        this.workItemReader = Objects.requireNonNull(workItemReader);
    }

    public int getTotalEstimatedHours(UUID workItemId, UUID userId)  {
        Objects.requireNonNull(workItemId, "workItemId");
        Objects.requireNonNull(userId, "userId");
        return workItemReader.getEstimatedHours(workItemId, userId);
    }
}

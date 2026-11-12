package org.example.application.workitem;

import org.example.domain.workitem.WorkItem;
import org.example.exception.WorkItemNotFoundException;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class DefaultWorkItemReader implements WorkItemReader {
    private final Map<UUID, WorkItem>  workItems = new HashMap<>();

    public DefaultWorkItemReader(Map<UUID, WorkItem> workItems) {
        this.workItems.putAll(workItems);
    }

    @Override
    public int getEstimatedHours(UUID workItemId, UUID userId) {
        WorkItem workItem = workItems.get(workItemId);
        if (workItem == null) {
            throw new WorkItemNotFoundException(workItemId);
        }

        return workItem.estimatedHours();
    }
}

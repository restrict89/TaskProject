package org.example.application.workitem;

import java.util.UUID;

public interface WorkItemReader {
    int getEstimatedHours(UUID workItemId, UUID userId);
}
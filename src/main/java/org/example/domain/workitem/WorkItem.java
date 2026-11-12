package org.example.domain.workitem;

import java.util.UUID;

public interface WorkItem {
    UUID getId();
    int estimatedHours();
}

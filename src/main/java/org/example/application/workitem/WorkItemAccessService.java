package org.example.application.workitem;

import java.util.UUID;

public interface WorkItemAccessService {
    void checkReadAccess(UUID workItemId, UUID userId);
}
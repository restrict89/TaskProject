package org.example.application.workitem;

import java.util.Objects;
import java.util.UUID;

public class SecuredWorkItemReader implements WorkItemReader {
    private final WorkItemReader delegate;
    private final WorkItemAccessService accessService;

    public SecuredWorkItemReader(WorkItemReader delegate, WorkItemAccessService accessService) {
        this.delegate = Objects.requireNonNull(delegate, "delegate");
        this.accessService = Objects.requireNonNull(accessService, "accessService");
    }


    @Override
    public int getEstimatedHours(UUID workItemId, UUID userId) {
        Objects.requireNonNull(workItemId, "workItemId");
        Objects.requireNonNull(userId, "userId");

        accessService.checkReadAccess(workItemId, userId);
        return delegate.getEstimatedHours(workItemId, userId);
    }
}

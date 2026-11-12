package org.example.exception;

import java.util.UUID;

public class WorkItemNotFoundException extends RuntimeException {
    public WorkItemNotFoundException(String message) {
        super(message);
    }

    public WorkItemNotFoundException(UUID workItemId) {
        super("WorkItem not found: " + workItemId);
    }
}

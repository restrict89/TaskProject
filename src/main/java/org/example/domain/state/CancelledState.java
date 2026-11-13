package org.example.domain.state;

import org.example.domain.TaskStatus;

public final class CancelledState extends AbstractTaskState {
    @Override
    protected TaskStatus status() {
        return TaskStatus.CANCELLED;
    }

    @Override
    public TaskStatus reopen() {
        return TaskStatus.TODO;
    }
}

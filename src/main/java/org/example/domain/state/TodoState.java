package org.example.domain.state;

import org.example.domain.TaskStatus;

public final class TodoState extends AbstractTaskState {
    @Override
    protected TaskStatus status() {
        return TaskStatus.TODO;
    }

    @Override
    public TaskStatus start() {
        return TaskStatus.IN_PROGRESS;
    }

    @Override
    public TaskStatus cancel() {
        return TaskStatus.CANCELLED;
    }
}

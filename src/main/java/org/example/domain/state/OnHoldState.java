package org.example.domain.state;

import org.example.domain.TaskStatus;

public final class OnHoldState extends AbstractTaskState {
    @Override
    protected TaskStatus status() {
        return TaskStatus.ON_HOLD;
    }

    @Override
    public TaskStatus resume() {
        return TaskStatus.IN_PROGRESS;
    }

    @Override
    public TaskStatus cancel() {
        return TaskStatus.CANCELLED;
    }
}

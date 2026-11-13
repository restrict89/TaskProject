package org.example.domain.state;

import org.example.domain.TaskStatus;

public final class InProgressState extends AbstractTaskState {
    @Override
    protected TaskStatus status() {
        return TaskStatus.IN_PROGRESS;
    }

    @Override
    public TaskStatus pause() {
        return TaskStatus.ON_HOLD;
    }

    @Override
    public TaskStatus complete() {
        return TaskStatus.DONE;
    }

    @Override
    public TaskStatus cancel() {
        return TaskStatus.CANCELLED;
    }
}

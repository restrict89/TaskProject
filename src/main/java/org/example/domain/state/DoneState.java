package org.example.domain.state;

import org.example.domain.TaskStatus;

public final class DoneState extends AbstractTaskState {
    @Override
    protected TaskStatus status() {
        return TaskStatus.DONE;
    }

    @Override
    public TaskStatus reopen() {
        return TaskStatus.TODO;
    }
}

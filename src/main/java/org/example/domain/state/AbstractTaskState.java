package org.example.domain.state;

import org.example.domain.TaskStatus;
import org.example.exception.InvalidTaskStateException;

public abstract class AbstractTaskState implements TaskState {
    protected abstract TaskStatus status();

    protected InvalidTaskStateException invalidTransition(String operation) {
        return new InvalidTaskStateException(
                "Cannot " + operation + " task in " + status() + " state"
        );
    }

    @Override
    public TaskStatus start() {
        throw invalidTransition("start");
    }

    @Override
    public TaskStatus pause() {
        throw invalidTransition("pause");
    }

    @Override
    public TaskStatus resume() {
        throw invalidTransition("resume");
    }

    @Override
    public TaskStatus complete() {
        throw invalidTransition("complete");
    }

    @Override
    public TaskStatus cancel() {
        throw invalidTransition("cancel");
    }

    @Override
    public TaskStatus reopen() {
        throw invalidTransition("reopen");
    }
}

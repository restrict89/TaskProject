package org.example.domain.state;

import org.example.domain.TaskStatus;

import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;

public final class TaskStateResolver {

    private final Map<TaskStatus, TaskState> states;

    public TaskStateResolver() {
        EnumMap<TaskStatus, TaskState> states = new EnumMap<>(TaskStatus.class);
        states.put(TaskStatus.TODO, new TodoState());
        states.put(TaskStatus.IN_PROGRESS, new InProgressState());
        states.put(TaskStatus.ON_HOLD, new OnHoldState());
        states.put(TaskStatus.DONE, new DoneState());
        states.put(TaskStatus.CANCELLED, new CancelledState());
        this.states = Map.copyOf(states);
    }

    public TaskState resolve(TaskStatus status) {
        Objects.requireNonNull(status, "status");

        if (states.size() != TaskStatus.values().length) {
            throw new IllegalStateException(
                    "Not all task states are registered"
            );
        }

        TaskState state = states.get(status);
        if (state == null) {
            throw new IllegalArgumentException("No task state registered for status: " + status);
        }
        return state;
    }
}

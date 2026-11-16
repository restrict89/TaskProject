package org.example.domain.iterator;

import org.example.domain.Task;
import org.example.domain.TaskStatus;

import java.util.Iterator;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;

public final class ActiveTaskIterator implements Iterator<Task> {

    private final List<Task> tasks;
    private int currentIndex;

    public ActiveTaskIterator(List<Task> tasks) {
        Objects.requireNonNull(tasks,  "tasks must not be null");
        this.tasks = List.copyOf(tasks);
    }

    @Override
    public boolean hasNext() {
        while (currentIndex < tasks.size()) {
            TaskStatus status = tasks.get(currentIndex).getStatus();
            if (status != TaskStatus.DONE && status != TaskStatus.CANCELLED) {
                return true;
            }
            currentIndex++;
        }
        return false;
    }

    @Override
    public Task next() {
        if (!hasNext()) {
            throw new NoSuchElementException("No active tasks remaining");
        }
        return tasks.get(currentIndex++);
    }
}

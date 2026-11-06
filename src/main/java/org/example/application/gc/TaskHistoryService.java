package org.example.application.gc;

import org.springframework.stereotype.Service;

import java.util.*;

@Service
public class TaskHistoryService {
    private static final int MAX_HISTORY_SIZE = 100;
    private final ArrayDeque<UUID> history = new ArrayDeque<>();

    synchronized public void remember(UUID taskId) {
        Objects.requireNonNull(taskId, "taskId");

        history.addLast(taskId);
        if (history.size() > MAX_HISTORY_SIZE) {
            history.removeFirst();
        }
    }

    public synchronized List<UUID> getHistory() {
        return List.copyOf(history);
    }
}
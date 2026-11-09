package org.example.application.concurency;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class TaskCompletionHistory {

    private final ConcurrentHashMap<UUID, List<UUID>> tasksByProject = new ConcurrentHashMap<>();

    public void add(UUID projectId, UUID taskId) {
        tasksByProject.computeIfAbsent(
                projectId,
                id -> Collections.synchronizedList(new ArrayList<>())
        ).add(taskId);
    }

    public List<UUID> getHistory(UUID projectId) {
        List<UUID> history = tasksByProject.get(projectId);

        if (history == null) {
            return List.of();
        }

        synchronized (history) {
            return List.copyOf(history);
        }
    }

    public int count(UUID projectId) {
        List<UUID> history = tasksByProject.get(projectId);

        return history == null ? 0 : history.size();
    }
}

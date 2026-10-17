package org.example.controller;

import jakarta.validation.Valid;
import org.example.application.TaskService;
import org.example.dto.request.AssignTaskRequest;
import org.example.dto.response.TaskResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/tasks")
public class TaskController {

    private final TaskService taskService;

    public TaskController(TaskService taskService) {
        this.taskService = taskService;
    }

    @GetMapping("/{taskId}")
    public ResponseEntity<TaskResponse> getTask(@PathVariable UUID taskId) {
        return ResponseEntity.ok(taskService.getTask(taskId));
    }

    @PutMapping("/{taskId}/assignee")
    public ResponseEntity<Void> assign(
            @PathVariable UUID taskId,
            @Valid @RequestBody AssignTaskRequest request
    ) {
        taskService.assign(taskId, request.userId());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{taskId}/complete")
    public ResponseEntity<Void> completeTask(
            @PathVariable UUID taskId
    ) {
        taskService.complete(taskId);
        return ResponseEntity.noContent().build();
    }
}

package org.example.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.example.domain.TaskPriority;

public record CreateTaskRequest(
        @NotBlank(message = "must not be blank")
        @Size(max = 100)
        String title,
        @Size(max = 1000)
        String description,
        @NotNull
        TaskPriority priority
) {
}

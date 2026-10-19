package org.example.dto.response;

import java.util.List;
import java.util.UUID;

public record ProjectResponse(UUID id, String name, List<TaskResponse> tasks) {
}

package org.example.application.concurency.dto;

import java.util.UUID;

public record ProjectSummary(
        UUID projectId,
        String projectName,
        String ownerName
) {}
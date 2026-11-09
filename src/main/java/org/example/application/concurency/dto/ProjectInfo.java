package org.example.application.concurency.dto;

import java.util.UUID;

public record ProjectInfo(
        UUID id,
        String name
) {}

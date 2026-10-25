package org.example.dto;

import org.example.domain.User;

public record RefreshRotationResult(
        User user,
        String refreshToken
) {
}
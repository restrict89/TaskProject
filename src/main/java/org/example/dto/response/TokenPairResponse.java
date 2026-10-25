package org.example.dto.response;

public record TokenPairResponse(String accessToken, String refreshToken, String tokenType) {
}

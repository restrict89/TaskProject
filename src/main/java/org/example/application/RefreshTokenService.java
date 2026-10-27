package org.example.application;

import org.example.domain.RefreshToken;
import org.example.domain.User;
import org.example.dto.RefreshRotationResult;
import org.example.exception.InvalidRefreshTokenException;
import org.example.repository.RefreshTokenRepository;
import org.example.security.RefreshTokenGenerator;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.Clock;
import java.time.Duration;
import java.util.Objects;

@Service
public class RefreshTokenService {
    private final RefreshTokenRepository repository;
    private final RefreshTokenGenerator generator;
    private final Clock clock;
    private final Duration ttl;

    public RefreshTokenService(
            RefreshTokenRepository repository,
            RefreshTokenGenerator generator,
            Clock clock,
            @Value("${security.refresh-token.ttl:P7D}") Duration ttl
    ) {
        this.repository = repository;
        this.generator = generator;
        this.clock = clock;
        if (ttl.isZero() || ttl.isNegative()) {
            throw new IllegalArgumentException("Refresh token TTL must be positive");
        }
        this.ttl = ttl;
    }

    @Transactional
    public String create(User user) {
        String token = generator.generate();
        String tokenHash = generator.hash(token);
        Instant now = Instant.now(clock);
        Instant expiresAt = now.plus(ttl);

        RefreshToken refreshToken = new RefreshToken(user, tokenHash, expiresAt, now);
        repository.save(refreshToken);

        return token;
    }

    @Transactional
    public RefreshRotationResult rotate(String rawToken) {
        RefreshToken refreshToken = revokeActiveToken(rawToken);
        String newRefreshToken = create(refreshToken.getUser());

        return new RefreshRotationResult(
                refreshToken.getUser(),
                newRefreshToken
        );
    }

    @Transactional
    public void revoke(String rawToken) {
        revokeActiveToken(rawToken);
    }

    private RefreshToken revokeActiveToken(String rawToken) {
        Objects.requireNonNull(rawToken, "rawToken");

        String tokenHash = generator.hash(rawToken);

        RefreshToken refreshToken = repository.findByTokenHashForUpdate(tokenHash)
                .orElseThrow(InvalidRefreshTokenException::new);

        Instant now = Instant.now(clock);
        if (refreshToken.getRevokedAt() != null
                || !refreshToken.getExpiresAt().isAfter(now)) {
            throw new InvalidRefreshTokenException();
        }

        refreshToken.revoke(now);
        return refreshToken;
    }
}

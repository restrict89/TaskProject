package org.example.security;

import org.example.application.RefreshTokenService;

import org.example.domain.RefreshToken;
import org.example.domain.User;
import org.example.repository.RefreshTokenRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;
import static org.example.testsupport.UserTestSupport.testUser;

class RefreshTokenServiceTest {
    private final RefreshTokenRepository repository = mock(RefreshTokenRepository.class);
    private final RefreshTokenGenerator generator = new RefreshTokenGenerator();
    private final Instant now = Instant.parse("2026-01-01T12:00:00Z");
    private final Clock clock = Clock.fixed(now, ZoneOffset.UTC);

    @Test
    void createsTokenUsingConfiguredLifetimeAndClock() {
        Duration ttl = Duration.ofHours(3);
        RefreshTokenService service = new RefreshTokenService(repository, generator, clock, ttl);
        User user = testUser("Alice", "alice@example.com");

        String token = service.create(user);

        ArgumentCaptor<RefreshToken> captor = ArgumentCaptor.forClass(RefreshToken.class);
        verify(repository).save(captor.capture());
        RefreshToken saved = captor.getValue();
        assertThat(saved.getUser()).isSameAs(user);
        assertThat(saved.getTokenHash()).isEqualTo(generator.hash(token)).isNotEqualTo(token);
        assertThat(saved.getCreatedAt()).isEqualTo(now);
        assertThat(saved.getExpiresAt()).isEqualTo(now.plus(ttl));
        assertThat(saved.getRevokedAt()).isNull();
    }

    @Test
    void rejectsNonPositiveLifetime() {
        for (Duration ttl : new Duration[]{Duration.ZERO, Duration.ofSeconds(-1)}) {
            assertThatThrownBy(() -> new RefreshTokenService(repository, generator, clock, ttl))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }
}

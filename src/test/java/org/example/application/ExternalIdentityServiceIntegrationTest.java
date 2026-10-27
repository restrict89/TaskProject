package org.example.application;

import org.example.domain.ExternalIdentity;
import org.example.domain.User;
import org.example.repository.ExternalIdentityRepository;
import org.example.repository.UserRepository;
import org.example.testsupport.TestRsaKeyConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Import;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = {
        "outbox.scheduler.enabled=false",
        "spring.jpa.hibernate.ddl-auto=validate"
})
@Import(TestRsaKeyConfig.class)
@Testcontainers
class ExternalIdentityServiceIntegrationTest {
    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17-alpine");

    @Autowired
    private ExternalIdentityService externalIdentityService;

    @Autowired
    private ExternalIdentityRepository externalIdentityRepository;

    @Autowired
    private UserRepository userRepository;

    @Test
    void shouldReturnSameUserWithoutCreatingDuplicatesOnRepeatedGoogleLogin() {
        long initialUserCount = userRepository.count();
        long initialIdentityCount = externalIdentityRepository.count();

        User firstLoginUser = externalIdentityService.findOrCreateGoogleUser(
                "google-sub-repeat", "repeat@gmail.com", "Alex");

        long userCountAfterFirstLogin = userRepository.count();
        long identityCountAfterFirstLogin = externalIdentityRepository.count();
        assertThat(userCountAfterFirstLogin).isEqualTo(initialUserCount + 1);
        assertThat(identityCountAfterFirstLogin).isEqualTo(initialIdentityCount + 1);

        User secondLoginUser = externalIdentityService.findOrCreateGoogleUser(
                "google-sub-repeat", "repeat@gmail.com", "Alex");

        assertThat(secondLoginUser.getId()).isEqualTo(firstLoginUser.getId());
        assertThat(userRepository.count()).isEqualTo(userCountAfterFirstLogin);
        assertThat(externalIdentityRepository.count()).isEqualTo(identityCountAfterFirstLogin);
    }

    @Test
    void shouldCreateGoogleUserAndExternalIdentity() {
        User user = externalIdentityService.findOrCreateGoogleUser(
                "google-sub-123", "alex@gmail.com", "Alex");

        assertThat(user.getId()).isNotNull();
        assertThat(user.getName()).isEqualTo("Alex");
        assertThat(user.getEmail()).isEqualTo("alex@gmail.com");
        assertThat(user.getPasswordHash()).isNull();

        User savedUser = userRepository.findById(user.getId()).orElseThrow();
        assertThat(savedUser.getName()).isEqualTo("Alex");
        assertThat(savedUser.getEmail()).isEqualTo("alex@gmail.com");
        assertThat(savedUser.getPasswordHash()).isNull();

        ExternalIdentity identity = externalIdentityRepository
                .findByProviderAndProviderSubject("google", "google-sub-123")
                .orElseThrow();

        assertThat(identity.getId()).isNotNull();
        assertThat(identity.getProvider()).isEqualTo("google");
        assertThat(identity.getProviderSubject()).isEqualTo("google-sub-123");
        assertThat(identity.getUser().getId()).isEqualTo(user.getId());
    }
}

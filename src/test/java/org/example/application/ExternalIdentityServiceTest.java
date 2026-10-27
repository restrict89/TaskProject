package org.example.application;

import org.example.domain.ExternalIdentity;
import org.example.domain.User;
import org.example.exception.AccountLinkRequiredException;
import org.example.repository.ExternalIdentityRepository;
import org.example.repository.UserRepository;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

class ExternalIdentityServiceTest {
    private final ExternalIdentityRepository identities = mock(ExternalIdentityRepository.class);
    private final UserRepository users = mock(UserRepository.class);
    private final ExternalIdentityService service = new ExternalIdentityService(identities, users);

    @Test
    void shouldReturnUserForExistingGoogleIdentity() {
        User user = new User("Alice", "alice@example.com");
        when(identities.findByProviderAndProviderSubject("google", "subject"))
                .thenReturn(Optional.of(new ExternalIdentity(user, "google", "subject")));

        assertThat(service.findOrCreateGoogleUser("subject", "changed@example.com", "Alice")).isSameAs(user);

        verifyNoInteractions(users);
        verify(identities).findByProviderAndProviderSubject("google", "subject");
        verifyNoMoreInteractions(identities);
    }

    @Test
    void shouldRequireExplicitLinkWhenEmailIsTaken() {
        when(identities.findByProviderAndProviderSubject("google", "subject"))
                .thenReturn(Optional.empty());
        when(users.existsByEmail("alice@example.com")).thenReturn(true);

        assertThatThrownBy(() -> service.findOrCreateGoogleUser("subject", "alice@example.com", "Alice"))
                .isInstanceOf(AccountLinkRequiredException.class);

        verify(users, never()).save(any());
        verify(identities, never()).save(any());
    }

    @Test
    void shouldCreateUserAndGoogleIdentityWithoutPassword() {
        when(identities.findByProviderAndProviderSubject("google", "subject"))
                .thenReturn(Optional.empty());
        when(users.existsByEmail("alice@example.com")).thenReturn(false);
        when(users.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        User user = service.findOrCreateGoogleUser("subject", "alice@example.com", "Alice");

        assertThat(user.getEmail()).isEqualTo("alice@example.com");
        assertThat(user.getName()).isEqualTo("Alice");
        assertThat(user.getPasswordHash()).isNull();
        var identity = org.mockito.ArgumentCaptor.forClass(ExternalIdentity.class);
        var order = inOrder(users, identities);
        order.verify(users).save(user);
        order.verify(identities).save(identity.capture());
        assertThat(identity.getValue().getUser()).isSameAs(user);
        assertThat(identity.getValue().getProvider()).isEqualTo("google");
        assertThat(identity.getValue().getProviderSubject()).isEqualTo("subject");
    }
}

package org.example.security;

import org.example.application.GoogleLoginService;
import org.example.dto.response.TokenPairResponse;
import org.junit.jupiter.api.Test;
import org.example.exception.AccountLinkRequiredException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class GoogleAuthenticationSuccessHandlerTest {
    @Test
    void shouldRedirectToFixedCallbackWithCookieAndClearSession() throws Exception {
        GoogleLoginService service = mock(GoogleLoginService.class);
        OidcUser principal = mock(OidcUser.class);
        when(principal.getSubject()).thenReturn("google-sub-123");
        when(principal.getEmail()).thenReturn("alex@gmail.com");
        when(principal.getEmailVerified()).thenReturn(true);
        when(principal.getFullName()).thenReturn("Alex");
        when(service.login("google-sub-123", "alex@gmail.com", "Alex"))
                .thenReturn(new TokenPairResponse("access-secret", "refresh-secret", "Bearer"));

        var authentication = UsernamePasswordAuthenticationToken.authenticated(principal, null, List.of());
        SecurityContextHolder.getContext().setAuthentication(authentication);
        var request = new MockHttpServletRequest();
        request.setParameter("redirect_uri", "https://untrusted.example");
        var session = (MockHttpSession) request.getSession();
        var response = new MockHttpServletResponse();

        new GoogleAuthenticationSuccessHandler(service)
                .onAuthenticationSuccess(request, response, authentication);

        assertThat(response.getStatus()).isEqualTo(302);
        assertThat(response.getRedirectedUrl()).isEqualTo("http://localhost:3000/auth/callback");
        assertThat(response.getHeader("Cache-Control")).isEqualTo("no-store");
        assertThat(response.getContentAsString()).isEmpty();
        var cookie = response.getCookie("refreshToken");
        assertThat(cookie).isNotNull();
        assertThat(cookie.getValue()).isEqualTo("refresh-secret");
        assertThat(cookie.isHttpOnly()).isTrue();
        assertThat(cookie.getSecure()).isTrue();
        assertThat(cookie.getPath()).isEqualTo("/api/auth");
        assertThat(cookie.getAttribute("SameSite")).isEqualTo("Lax");
        assertThat(session.isInvalid()).isTrue();
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void shouldClearAuthenticationAndReturnConflictWhenAccountLinkIsRequired(boolean hasSession)
            throws Exception {
        GoogleLoginService service = mock(GoogleLoginService.class);
        OidcUser principal = mock(OidcUser.class);
        when(principal.getSubject()).thenReturn("google-sub-123");
        when(principal.getEmail()).thenReturn("alex@gmail.com");
        when(principal.getEmailVerified()).thenReturn(true);
        when(principal.getFullName()).thenReturn("Alex");
        when(service.login("google-sub-123", "alex@gmail.com", "Alex"))
                .thenThrow(new AccountLinkRequiredException("Internal account details"));

        var authentication = UsernamePasswordAuthenticationToken.authenticated(principal, null, List.of());
        SecurityContextHolder.getContext().setAuthentication(authentication);
        var request = new MockHttpServletRequest();
        var response = new MockHttpServletResponse();
        MockHttpSession session = hasSession ? (MockHttpSession) request.getSession() : null;

        new GoogleAuthenticationSuccessHandler(service)
                .onAuthenticationSuccess(request, response, authentication);

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        if (session != null) {
            assertThat(session.isInvalid()).isTrue();
        }
        assertThat(request.getSession(false)).isNull();
        assertThat(response.getStatus()).isEqualTo(409);
        assertThat(response.getContentAsString()).isEqualTo("Account linking required");
        verify(service).login("google-sub-123", "alex@gmail.com", "Alex");
    }
}

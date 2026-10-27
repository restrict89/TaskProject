package org.example.security;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import org.example.application.GoogleLoginService;
import org.example.dto.response.TokenPairResponse;
import org.example.exception.AccountLinkRequiredException;
import org.jspecify.annotations.NonNull;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

@Component
@RequiredArgsConstructor
public class GoogleAuthenticationSuccessHandler
        implements AuthenticationSuccessHandler {

    private final GoogleLoginService googleLoginService;

    @Override
    public void onAuthenticationSuccess(
            @NonNull HttpServletRequest request,
            @NonNull HttpServletResponse response,
            Authentication authentication
    ) throws IOException, ServletException {

        OidcUser oidcUser = (OidcUser) authentication.getPrincipal();
        String subject = oidcUser.getSubject();
        String email = oidcUser.getEmail();
        Boolean emailVerified = oidcUser.getEmailVerified();
        String name = oidcUser.getFullName();

        if (!Boolean.TRUE.equals(emailVerified)
                || email == null
                || email.isBlank()) {
            clearAuthenticationAndSession(request);
            response.sendError(
                    HttpServletResponse.SC_FORBIDDEN,
                    "Verified email is required"
            );
            return;
        }

        if (name == null || name.isBlank()) {
            name = email;
        }
        try {
            TokenPairResponse tokenPairResponse = googleLoginService.login(subject, email, name);
            response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
            addRefreshTokenCookie(response, tokenPairResponse.refreshToken());
            clearAuthenticationAndSession(request);
        } catch (AccountLinkRequiredException ex) {
            clearAuthenticationAndSession(request);
            response.setStatus(HttpServletResponse.SC_CONFLICT);
            response.setContentType("text/plain");
            response.setCharacterEncoding(StandardCharsets.UTF_8.name());
            response.getWriter().write("Account linking required");
            return;
        }
        finally {
            clearAuthenticationAndSession(request);
        }

        response.sendRedirect("http://localhost:3000/auth/callback");
    }

    private void clearAuthenticationAndSession(HttpServletRequest request) {
        SecurityContextHolder.clearContext();
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
    }

    private void addRefreshTokenCookie(
            HttpServletResponse response,
            String refreshToken
    ) {
        ResponseCookie cookie = ResponseCookie.from("refreshToken", refreshToken)
                .httpOnly(true)
                .secure(true)
                .sameSite("Lax")
                .path("/api/auth")
                .maxAge(Duration.ofDays(7))
                .build();
        response.addHeader("Set-Cookie", cookie.toString());
    }

}

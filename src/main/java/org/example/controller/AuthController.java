package org.example.controller;

import jakarta.validation.Valid;
import org.example.dto.request.LoginRequest;
import org.example.dto.request.RefreshTokenRequest;
import org.example.dto.response.AccessTokenResponse;
import org.example.dto.response.TokenPairResponse;
import org.example.application.AuthService;
import org.example.exception.InvalidRefreshTokenException;
import org.springframework.http.ResponseCookie;
import org.springframework.http.HttpHeaders;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;

import java.time.Duration;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    public TokenPairResponse login(@RequestBody LoginRequest request) {
        return authService.login(request.email(), request.password());
    }

    @PostMapping("/refresh")
    public TokenPairResponse refresh(
            @Valid @RequestBody RefreshTokenRequest request
    ) {
        return authService.refresh(request.refreshToken());
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(
            @Valid @RequestBody RefreshTokenRequest request
    ) {
        authService.revoke(request.refreshToken());

        return ResponseEntity.noContent().build();
    }

    @PostMapping("/refresh-cookie")
    public ResponseEntity<AccessTokenResponse> refreshFromCookie(
            @CookieValue("refreshToken") String refreshToken
    ) {
        TokenPairResponse tokenPairResponse = authService.refresh(refreshToken);

        ResponseCookie cookie = ResponseCookie.from("refreshToken", tokenPairResponse.refreshToken())
                .httpOnly(true)
                .secure(true)
                .sameSite("Lax")
                .path("/api/auth")
                .maxAge(Duration.ofDays(7))
                .build();

        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookie.toString())
                .cacheControl(CacheControl.noStore())
                .body(new AccessTokenResponse(tokenPairResponse.accessToken(), tokenPairResponse.tokenType()));
    }

    @PostMapping("/logout-cookie")
    public ResponseEntity<Void> logoutFromCookie(
            @CookieValue(value = "refreshToken", required = false)
            String refreshToken
    ) {
        if (refreshToken != null) {
            try {
                authService.revoke(refreshToken);
            } catch (InvalidRefreshTokenException ignored) {
                // An invalid or already revoked token must not prevent logout.
            }
        }

        ResponseCookie cookie = ResponseCookie.from("refreshToken", "")
                .httpOnly(true)
                .secure(true)
                .sameSite("Lax")
                .path("/api/auth")
                .maxAge(Duration.ZERO)
                .build();

        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, cookie.toString())
                .cacheControl(CacheControl.noStore())
                .build();
    }

    @GetMapping("/csrf")
    public ResponseEntity<Void> csrf(CsrfToken csrfToken) {
        csrfToken.getToken();
        return ResponseEntity.noContent()
                .cacheControl(CacheControl.noStore())
                .build();
    }
}

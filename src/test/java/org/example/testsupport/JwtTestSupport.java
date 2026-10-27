package org.example.testsupport;

import org.example.application.JwtService;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.List;

public final class JwtTestSupport {
    private JwtTestSupport() {
    }

    public static String bearerToken(JwtService jwtService) {
        return "Bearer " + jwtService.generateToken(UsernamePasswordAuthenticationToken.authenticated(
                "test@example.com", null, List.of(new SimpleGrantedAuthority("ROLE_USER"))));
    }
}

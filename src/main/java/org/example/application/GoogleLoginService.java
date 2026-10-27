package org.example.application;

import lombok.RequiredArgsConstructor;
import org.example.domain.User;
import org.example.dto.response.TokenPairResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class GoogleLoginService {

    private final ExternalIdentityService externalIdentityService;
    private final JwtService jwtService;
    private final RefreshTokenService refreshTokenService;

    @Transactional
    public TokenPairResponse login(
            String subject,
            String email,
            String name
    ) {
        User user = externalIdentityService.findOrCreateGoogleUser(subject, email, name);
        Authentication authentication = UsernamePasswordAuthenticationToken.authenticated(
                user.getEmail(),
                null,
                List.of(new SimpleGrantedAuthority("USER"))
        );
        String accessToken = jwtService.generateToken(authentication);
        String refreshToken = refreshTokenService.create(user);
        return new TokenPairResponse(accessToken, refreshToken, "Bearer");
    }
}

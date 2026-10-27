package org.example.application;

import org.example.domain.User;
import org.example.dto.RefreshRotationResult;
import org.example.dto.response.TokenPairResponse;
import org.example.repository.UserRepository;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final AuthenticationManager authenticationManager;

    private final JwtService jwtService;

    private final RefreshTokenService refreshTokenService;

    private final DatabaseUserDetailsService databaseUserDetailsService;

    private final UserRepository userRepository;

    public AuthService(
            AuthenticationManager authenticationManager,
            JwtService jwtService,
            RefreshTokenService refreshTokenService,
            DatabaseUserDetailsService databaseUserDetailsService,
            UserRepository userRepository
    ) {
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
        this.refreshTokenService = refreshTokenService;
        this.databaseUserDetailsService = databaseUserDetailsService;
        this.userRepository = userRepository;
    }

    @Transactional
    public TokenPairResponse login(String email, String password) {
        UsernamePasswordAuthenticationToken token =
                new UsernamePasswordAuthenticationToken(email, password);
        Authentication authentication = authenticationManager.authenticate(token);

        String accessToken = jwtService.generateToken(authentication);
        User user = userRepository.findByEmail(authentication.getName())
                .orElseThrow(() -> new BadCredentialsException("Invalid email or password"));
        String refreshToken = refreshTokenService.create(user);

        return new TokenPairResponse(accessToken, refreshToken, "Bearer");
    }

    @Transactional
    public TokenPairResponse refresh(String rawRefreshToken) {
        RefreshRotationResult result = refreshTokenService.rotate(rawRefreshToken);

        User user = result.user();

        UserDetails userDetails = databaseUserDetailsService.loadUserByUsername(user.getEmail());

        Authentication authentication = new UsernamePasswordAuthenticationToken(
                userDetails,
                null,
                userDetails.getAuthorities()
        );

        String accessToken = jwtService.generateToken(authentication);

        return new TokenPairResponse(accessToken, result.refreshToken(), "Bearer");
    }

    @Transactional
    public void revoke(String rawToken) {
        refreshTokenService.revoke(rawToken);
    }
}

package org.example.controller;

import org.example.security.AuthService;
import org.example.security.JwtService;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.hamcrest.Matchers.aMapWithSize;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class AuthenticationExceptionHandlerTest {

    @ParameterizedTest
    @ValueSource(strings = {"Unknown email: user@example.com", "Password does not match"})
    void shouldReturnSameUnauthorizedResponseWithoutInternalDetails(String internalMessage) throws Exception {
        AuthService authService = mock(AuthService.class);
        JwtService jwtService = mock(JwtService.class);
        when(authService.login("user@example.com", "wrong-password"))
                .thenThrow(new BadCredentialsException(internalMessage));
        MockMvc mvc = MockMvcBuilders.standaloneSetup(new AuthController(authService, jwtService))
                .setControllerAdvice(new AuthenticationExceptionHandler())
                .build();

        mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"user@example.com","password":"wrong-password"}
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$", aMapWithSize(2)))
                .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"))
                .andExpect(jsonPath("$.message").value("Invalid email or password"));

        verifyNoInteractions(jwtService);
    }
}

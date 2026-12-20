package com.virtualca.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.virtualca.config.SecurityConfig;
import com.virtualca.dto.AuthResponse;
import com.virtualca.dto.LoginRequest;
import com.virtualca.dto.RegisterRequest;
import com.virtualca.dto.UserResponse;
import com.virtualca.exception.DuplicateEmailException;
import com.virtualca.exception.GlobalExceptionHandler;
import com.virtualca.security.JwtTokenProvider;
import com.virtualca.service.AuthService;
import com.virtualca.service.RefreshTokenService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.test.web.servlet.MockMvc;

import java.time.OffsetDateTime;
import java.util.Collections;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(AuthController.class)
@Import({SecurityConfig.class, GlobalExceptionHandler.class})
class AuthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private AuthService authService;

    @MockBean
    private RefreshTokenService refreshTokenService;

    @MockBean
    private JwtTokenProvider jwtTokenProvider;

    @Test
    void register_validRequest_returnsCreatedWithToken() throws Exception {
        RegisterRequest request = new RegisterRequest("Atharva Patrikar", "atharva@example.com", "password123");
        UserResponse userResponse = new UserResponse(UUID.randomUUID(), "Atharva Patrikar", "atharva@example.com", true, OffsetDateTime.now());
        AuthResponse authResponse = new AuthResponse("mock.jwt.token", "Bearer", userResponse, Collections.emptyList());

        when(authService.register(any(RegisterRequest.class))).thenReturn(authResponse);
        when(jwtTokenProvider.getExpirationMs()).thenReturn(86400000L);

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.token").value("mock.jwt.token"))
                .andExpect(jsonPath("$.user.email").value("atharva@example.com"))
                .andExpect(header().exists("Set-Cookie"));
    }

    @Test
    void register_duplicateEmail_returnsBadRequest() throws Exception {
        RegisterRequest request = new RegisterRequest("Atharva Patrikar", "duplicate@example.com", "password123");
        when(authService.register(any(RegisterRequest.class)))
                .thenThrow(new DuplicateEmailException("An account with this email address already exists"));

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("An account with this email address already exists"))
                .andExpect(jsonPath("$.fieldErrors.email").value("An account with this email address already exists"));
    }

    @Test
    void register_invalidValidationFields_returnsBadRequest() throws Exception {
        RegisterRequest request = new RegisterRequest("", "invalid-email", "123");

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.fieldErrors.fullName").exists())
                .andExpect(jsonPath("$.fieldErrors.email").exists())
                .andExpect(jsonPath("$.fieldErrors.password").exists());
    }

    @Test
    void register_dataIntegrityViolation_returnsConflictWithStructuredJson() throws Exception {
        RegisterRequest request = new RegisterRequest("Atharva Patrikar", "race@example.com", "password123");
        when(authService.register(any(RegisterRequest.class)))
                .thenThrow(new DataIntegrityViolationException("duplicate key value violates unique constraint"));

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("Conflict"))
                .andExpect(jsonPath("$.message").exists());
    }

    @Test
    void login_validCredentials_returnsOkWithToken() throws Exception {
        LoginRequest request = new LoginRequest("user@example.com", "password123");
        UserResponse userResponse = new UserResponse(UUID.randomUUID(), "Test User", "user@example.com", true, OffsetDateTime.now());
        AuthResponse authResponse = new AuthResponse("signed.jwt.token", "Bearer", userResponse, Collections.emptyList());

        when(authService.login(any(LoginRequest.class))).thenReturn(authResponse);
        when(jwtTokenProvider.getExpirationMs()).thenReturn(86400000L);

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").value("signed.jwt.token"))
                .andExpect(jsonPath("$.user.email").value("user@example.com"))
                .andExpect(header().exists("Set-Cookie"));
    }

    @Test
    void login_badCredentials_returnsUnauthorized() throws Exception {
        LoginRequest request = new LoginRequest("user@example.com", "wrongPassword");
        when(authService.login(any(LoginRequest.class)))
                .thenThrow(new BadCredentialsException("Invalid email or password"));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.message").value("Invalid email or password"));
    }

    @Test
    void logout_returnsOkWithClearedCookie() throws Exception {
        mockMvc.perform(post("/api/auth/logout"))
                .andExpect(status().isOk())
                .andExpect(header().string("Set-Cookie", org.hamcrest.Matchers.containsString("Max-Age=0")));
    }
}

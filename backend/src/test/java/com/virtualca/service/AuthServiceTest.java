package com.virtualca.service;

import com.virtualca.dto.AuthResponse;
import com.virtualca.dto.LoginRequest;
import com.virtualca.dto.RegisterRequest;
import com.virtualca.exception.DuplicateEmailException;
import com.virtualca.model.OrganizationMember;
import com.virtualca.model.User;
import com.virtualca.repository.OrganizationMemberRepository;
import com.virtualca.repository.UserRepository;
import com.virtualca.security.JwtTokenProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.OffsetDateTime;
import java.util.Collections;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class AuthServiceTest {

    private UserRepository userRepository;
    private OrganizationMemberRepository organizationMemberRepository;
    private PasswordEncoder passwordEncoder;
    private JwtTokenProvider jwtTokenProvider;
    private AuthService authService;

    @BeforeEach
    void setUp() {
        userRepository = Mockito.mock(UserRepository.class);
        organizationMemberRepository = Mockito.mock(OrganizationMemberRepository.class);
        passwordEncoder = new BCryptPasswordEncoder();
        jwtTokenProvider = new JwtTokenProvider("test_secret_key_that_is_at_least_32_bytes_long_12345", 3600000);
        authService = new AuthService(userRepository, organizationMemberRepository, passwordEncoder, jwtTokenProvider);
    }

    @Test
    void register_successfulRegistration_hashesPasswordAndGeneratesJwt() {
        RegisterRequest request = new RegisterRequest("Atharva Patrikar", "atharva@example.com", "securePassword123");
        when(userRepository.existsByEmail("atharva@example.com")).thenReturn(false);

        UUID generatedId = UUID.randomUUID();
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User u = invocation.getArgument(0);
            u.setId(generatedId);
            u.setCreatedAt(OffsetDateTime.now());
            return u;
        });

        AuthResponse response = authService.register(request);

        assertNotNull(response);
        assertNotNull(response.getToken());
        assertEquals("atharva@example.com", response.getUser().getEmail());
        assertEquals("Atharva Patrikar", response.getUser().getFullName());
        assertTrue(jwtTokenProvider.validateToken(response.getToken()));
        assertEquals(generatedId, jwtTokenProvider.getUserIdFromToken(response.getToken()));

        // Verify password was hashed with BCrypt and not stored plain text
        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(userCaptor.capture());
        User savedUser = userCaptor.getValue();
        assertNotEquals("securePassword123", savedUser.getPasswordHash());
        assertTrue(passwordEncoder.matches("securePassword123", savedUser.getPasswordHash()));
    }

    @Test
    void register_duplicateEmail_throwsDuplicateEmailException() {
        RegisterRequest request = new RegisterRequest("Atharva Patrikar", "existing@example.com", "password123");
        when(userRepository.existsByEmail("existing@example.com")).thenReturn(true);

        assertThrows(DuplicateEmailException.class, () -> authService.register(request));
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void login_successfulCredentials_returnsAuthResponseWithTokenAndOrgs() {
        UUID userId = UUID.randomUUID();
        UUID orgId = UUID.randomUUID();
        String rawPassword = "myPassword456";
        String encodedPassword = passwordEncoder.encode(rawPassword);

        User user = User.builder()
                .id(userId)
                .fullName("John Doe")
                .email("john@example.com")
                .passwordHash(encodedPassword)
                .active(true)
                .build();

        when(userRepository.findByEmail("john@example.com")).thenReturn(Optional.of(user));
        when(organizationMemberRepository.findByUserId(userId)).thenReturn(
                Collections.singletonList(new OrganizationMember(UUID.randomUUID(), userId, orgId, "OWNER", OffsetDateTime.now()))
        );

        LoginRequest request = new LoginRequest("john@example.com", rawPassword);
        AuthResponse response = authService.login(request);

        assertNotNull(response);
        assertNotNull(response.getToken());
        assertEquals(1, response.getOrganizationIds().size());
        assertEquals(orgId, response.getOrganizationIds().get(0));
        assertTrue(jwtTokenProvider.validateToken(response.getToken()));
        assertEquals(userId, jwtTokenProvider.getUserIdFromToken(response.getToken()));
    }

    @Test
    void login_wrongPassword_throwsBadCredentialsExceptionWithoutLeakingDetails() {
        String encodedPassword = passwordEncoder.encode("correctPassword");
        User user = User.builder()
                .id(UUID.randomUUID())
                .email("user@example.com")
                .passwordHash(encodedPassword)
                .active(true)
                .build();

        when(userRepository.findByEmail("user@example.com")).thenReturn(Optional.of(user));

        LoginRequest request = new LoginRequest("user@example.com", "wrongPassword");
        BadCredentialsException ex = assertThrows(BadCredentialsException.class, () -> authService.login(request));
        assertEquals("Invalid email or password", ex.getMessage());
    }

    @Test
    void login_unknownEmail_throwsBadCredentialsExceptionWithoutLeakingEmailExistence() {
        when(userRepository.findByEmail("unknown@example.com")).thenReturn(Optional.empty());

        LoginRequest request = new LoginRequest("unknown@example.com", "anyPassword");
        BadCredentialsException ex = assertThrows(BadCredentialsException.class, () -> authService.login(request));
        assertEquals("Invalid email or password", ex.getMessage());
    }
}

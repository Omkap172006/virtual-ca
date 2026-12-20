package com.virtualca.service;

import com.virtualca.dto.AuthResponse;
import com.virtualca.dto.LoginRequest;
import com.virtualca.dto.RegisterRequest;
import com.virtualca.dto.UserResponse;
import com.virtualca.exception.DuplicateEmailException;
import com.virtualca.model.OrganizationMember;
import com.virtualca.model.User;
import com.virtualca.repository.OrganizationMemberRepository;
import com.virtualca.repository.UserRepository;
import com.virtualca.security.JwtTokenProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.List;
import java.util.UUID;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final OrganizationMemberRepository organizationMemberRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;
    private final RefreshTokenService refreshTokenService;

    @Autowired
    public AuthService(UserRepository userRepository,
                       OrganizationMemberRepository organizationMemberRepository,
                       PasswordEncoder passwordEncoder,
                       JwtTokenProvider jwtTokenProvider,
                       RefreshTokenService refreshTokenService) {
        this.userRepository = userRepository;
        this.organizationMemberRepository = organizationMemberRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtTokenProvider = jwtTokenProvider;
        this.refreshTokenService = refreshTokenService;
    }

    public AuthService(UserRepository userRepository,
                       OrganizationMemberRepository organizationMemberRepository,
                       PasswordEncoder passwordEncoder,
                       JwtTokenProvider jwtTokenProvider) {
        this(userRepository, organizationMemberRepository, passwordEncoder, jwtTokenProvider, null);
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String normalizedEmail = request.getEmail().toLowerCase().trim();

        if (userRepository.existsByEmail(normalizedEmail)) {
            throw new DuplicateEmailException("An account with this email address already exists");
        }

        String hashedPassword = passwordEncoder.encode(request.getPassword());

        User user = User.builder()
                .fullName(request.getFullName().trim())
                .email(normalizedEmail)
                .passwordHash(hashedPassword)
                .active(true)
                .build();

        User savedUser = userRepository.save(user);

        String token = jwtTokenProvider.generateToken(savedUser.getId(), savedUser.getEmail());
        String refresh = refreshTokenService != null
                ? refreshTokenService.issueNewFamily(savedUser.getId()).rawToken()
                : null;
        UserResponse userResponse = mapToUserResponse(savedUser);

        return AuthResponse.builder()
                .token(token)
                .refreshToken(refresh)
                .expiresIn(jwtTokenProvider.getExpirationMs() / 1000)
                .type("Bearer")
                .user(userResponse)
                .organizationIds(Collections.emptyList())
                .build();
    }

    @Transactional
    public AuthResponse login(LoginRequest request) {
        String normalizedEmail = request.getEmail().toLowerCase().trim();

        User user = userRepository.findByEmail(normalizedEmail)
                .orElseThrow(() -> new BadCredentialsException("Invalid email or password"));

        if (!passwordEncoder.matches(request.getPassword(), user.getPasswordHash()) || !user.isActive()) {
            throw new BadCredentialsException("Invalid email or password");
        }

        String token = jwtTokenProvider.generateToken(user.getId(), user.getEmail());
        String refresh = refreshTokenService != null
                ? refreshTokenService.issueNewFamily(user.getId()).rawToken()
                : null;
        UserResponse userResponse = mapToUserResponse(user);

        List<UUID> orgIds = organizationMemberRepository.findByUserId(user.getId())
                .stream()
                .map(OrganizationMember::getOrganizationId)
                .toList();

        return AuthResponse.builder()
                .token(token)
                .refreshToken(refresh)
                .expiresIn(jwtTokenProvider.getExpirationMs() / 1000)
                .type("Bearer")
                .user(userResponse)
                .organizationIds(orgIds)
                .build();
    }

    @Transactional(noRollbackFor = BadCredentialsException.class)
    public AuthResponse refresh(String rawRefreshToken) {
        if (refreshTokenService == null) {
            throw new IllegalStateException("Refresh token service is not configured");
        }
        RefreshTokenService.IssuedRefreshToken rotated = refreshTokenService.rotate(rawRefreshToken);
        User user = userRepository.findById(rotated.userId())
                .orElseThrow(() -> new BadCredentialsException("User not found"));
        if (!user.isActive()) {
            throw new BadCredentialsException("User account is inactive");
        }
        String accessToken = jwtTokenProvider.generateToken(user.getId(), user.getEmail());
        List<UUID> orgIds = organizationMemberRepository.findByUserId(user.getId())
                .stream()
                .map(OrganizationMember::getOrganizationId)
                .toList();

        return AuthResponse.builder()
                .token(accessToken)
                .refreshToken(rotated.rawToken())
                .expiresIn(jwtTokenProvider.getExpirationMs() / 1000)
                .type("Bearer")
                .user(mapToUserResponse(user))
                .organizationIds(orgIds)
                .build();
    }

    @Transactional
    public void logout(String rawRefreshToken) {
        if (refreshTokenService != null && rawRefreshToken != null && !rawRefreshToken.isBlank()) {
            refreshTokenService.revoke(rawRefreshToken, "LOGOUT");
        }
    }

    @Transactional
    public int logoutAll(UUID userId) {
        if (refreshTokenService == null) {
            return 0;
        }
        return refreshTokenService.revokeAllForUser(userId, "LOGOUT_ALL");
    }

    @Transactional(readOnly = true)
    public UserResponse getCurrentUser(UUID userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new BadCredentialsException("User not found"));
        return mapToUserResponse(user);
    }

    private UserResponse mapToUserResponse(User user) {
        return UserResponse.builder()
                .id(user.getId())
                .fullName(user.getFullName())
                .email(user.getEmail())
                .active(user.isActive())
                .createdAt(user.getCreatedAt())
                .build();
    }
}

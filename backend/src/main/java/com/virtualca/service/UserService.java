package com.virtualca.service;

import com.virtualca.dto.AccountUpdateRequest;
import com.virtualca.dto.EmailChangeRequest;
import com.virtualca.dto.PasswordChangeRequest;
import com.virtualca.dto.UserResponse;
import com.virtualca.exception.DuplicateEmailException;
import com.virtualca.exception.ResourceNotFoundException;
import com.virtualca.model.User;
import com.virtualca.repository.UserRepository;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final RefreshTokenService refreshTokenService;

    @Autowired
    public UserService(UserRepository userRepository,
                       PasswordEncoder passwordEncoder,
                       RefreshTokenService refreshTokenService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.refreshTokenService = refreshTokenService;
    }

    public UserService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this(userRepository, passwordEncoder, null);
    }

    @Transactional(readOnly = true)
    public UserResponse getUserProfile(UUID userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + userId));
        return mapToResponse(user);
    }

    @Transactional
    public UserResponse updateProfile(UUID userId, @Valid AccountUpdateRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + userId));
        user.setFullName(request.getFullName().trim());
        User saved = userRepository.save(user);
        return mapToResponse(saved);
    }

    @Transactional
    public void changePassword(UUID userId, @Valid PasswordChangeRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + userId));

        if (!passwordEncoder.matches(request.getCurrentPassword(), user.getPasswordHash())) {
            throw new IllegalArgumentException("Current password does not match");
        }

        user.setPasswordHash(passwordEncoder.encode(request.getNewPassword()));
        userRepository.save(user);
        if (refreshTokenService != null) {
            refreshTokenService.revokeAllForUser(userId, "PASSWORD_CHANGED");
        }
    }

    @Transactional
    public UserResponse changeEmail(UUID userId, @Valid EmailChangeRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + userId));

        if (!passwordEncoder.matches(request.getCurrentPassword(), user.getPasswordHash())) {
            throw new IllegalArgumentException("Current password does not match");
        }

        String newEmail = request.getNewEmail().trim().toLowerCase();
        if (newEmail.equalsIgnoreCase(user.getEmail())) {
            return mapToResponse(user);
        }

        if (userRepository.findByEmail(newEmail).filter(u -> !u.getId().equals(userId)).isPresent()) {
            throw new DuplicateEmailException("Email is already in use by another account: " + newEmail);
        }

        user.setEmail(newEmail);
        User saved = userRepository.save(user);
        return mapToResponse(saved);
    }

    private UserResponse mapToResponse(User user) {
        return UserResponse.builder()
                .id(user.getId())
                .fullName(user.getFullName())
                .email(user.getEmail())
                .active(user.isActive())
                .createdAt(user.getCreatedAt())
                .build();
    }
}


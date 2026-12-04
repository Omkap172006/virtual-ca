package com.virtualca.service;

import com.virtualca.dto.AccountUpdateRequest;
import com.virtualca.dto.EmailChangeRequest;
import com.virtualca.dto.PasswordChangeRequest;
import com.virtualca.dto.UserResponse;
import com.virtualca.exception.DuplicateEmailException;
import com.virtualca.exception.ResourceNotFoundException;
import com.virtualca.model.User;
import com.virtualca.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class UserServiceTest {

    private UserRepository userRepository;
    private PasswordEncoder passwordEncoder;
    private UserService userService;

    @BeforeEach
    void setUp() {
        userRepository = Mockito.mock(UserRepository.class);
        passwordEncoder = Mockito.mock(PasswordEncoder.class);
        userService = new UserService(userRepository, passwordEncoder);
    }

    @Test
    void getUserProfile_exists_returnsProfile() {
        UUID userId = UUID.randomUUID();
        User user = User.builder().id(userId).fullName("Atharva").email("atharva@test.com").active(true).build();
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));

        UserResponse resp = userService.getUserProfile(userId);
        assertNotNull(resp);
        assertEquals("Atharva", resp.getFullName());
        assertEquals("atharva@test.com", resp.getEmail());
    }

    @Test
    void updateProfile_validRequest_updatesName() {
        UUID userId = UUID.randomUUID();
        User user = User.builder().id(userId).fullName("Old Name").email("user@test.com").active(true).build();
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        AccountUpdateRequest req = new AccountUpdateRequest("New Name");
        UserResponse resp = userService.updateProfile(userId, req);

        assertEquals("New Name", resp.getFullName());
        verify(userRepository, times(1)).save(user);
    }

    @Test
    void changePassword_validCurrentPassword_success() {
        UUID userId = UUID.randomUUID();
        User user = User.builder().id(userId).passwordHash("encodedHash").build();
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("OldPass123!", "encodedHash")).thenReturn(true);
        when(passwordEncoder.encode("NewPass123!")).thenReturn("newEncodedHash");

        PasswordChangeRequest req = new PasswordChangeRequest("OldPass123!", "NewPass123!");
        assertDoesNotThrow(() -> userService.changePassword(userId, req));

        assertEquals("newEncodedHash", user.getPasswordHash());
        verify(userRepository, times(1)).save(user);
    }

    @Test
    void changePassword_invalidCurrentPassword_throwsException() {
        UUID userId = UUID.randomUUID();
        User user = User.builder().id(userId).passwordHash("encodedHash").build();
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("WrongPass", "encodedHash")).thenReturn(false);

        PasswordChangeRequest req = new PasswordChangeRequest("WrongPass", "NewPass123!");
        assertThrows(IllegalArgumentException.class, () -> userService.changePassword(userId, req));
    }

    @Test
    void changeEmail_emailInUseByOther_throwsDuplicateEmailException() {
        UUID userId = UUID.randomUUID();
        UUID otherUserId = UUID.randomUUID();
        User user = User.builder().id(userId).email("old@test.com").passwordHash("encodedHash").build();
        User otherUser = User.builder().id(otherUserId).email("taken@test.com").build();

        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("CorrectPass", "encodedHash")).thenReturn(true);
        when(userRepository.findByEmail("taken@test.com")).thenReturn(Optional.of(otherUser));

        EmailChangeRequest req = new EmailChangeRequest("taken@test.com", "CorrectPass");
        assertThrows(DuplicateEmailException.class, () -> userService.changeEmail(userId, req));
    }
}


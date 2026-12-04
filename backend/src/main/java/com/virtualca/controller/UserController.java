
package com.virtualca.controller;

import com.virtualca.dto.AccountUpdateRequest;
import com.virtualca.dto.EmailChangeRequest;
import com.virtualca.dto.PasswordChangeRequest;
import com.virtualca.dto.UserResponse;
import com.virtualca.security.UserPrincipal;
import com.virtualca.service.UserService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping("/me")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<UserResponse> getProfile(@AuthenticationPrincipal UserPrincipal principal) {
        UserResponse response = userService.getUserProfile(principal.getId());
        return ResponseEntity.ok(response);
    }

    @PutMapping("/me")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<UserResponse> updateProfile(@Valid @RequestBody AccountUpdateRequest request,
                                                      @AuthenticationPrincipal UserPrincipal principal) {
        UserResponse response = userService.updateProfile(principal.getId(), request);
        return ResponseEntity.ok(response);
    }

    @PutMapping("/me/password")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Void> changePassword(@Valid @RequestBody PasswordChangeRequest request,
                                               @AuthenticationPrincipal UserPrincipal principal) {
        userService.changePassword(principal.getId(), request);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/me/email")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<UserResponse> changeEmail(@Valid @RequestBody EmailChangeRequest request,
                                                    @AuthenticationPrincipal UserPrincipal principal) {
        UserResponse response = userService.changeEmail(principal.getId(), request);
        return ResponseEntity.ok(response);
    }
}


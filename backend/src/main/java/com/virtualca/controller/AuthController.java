package com.virtualca.controller;

import com.virtualca.dto.AuthResponse;
import com.virtualca.dto.LoginRequest;
import com.virtualca.dto.RegisterRequest;
import com.virtualca.dto.UserResponse;
import com.virtualca.security.JwtTokenProvider;
import com.virtualca.security.UserPrincipal;
import com.virtualca.service.AuthService;
import com.virtualca.service.RefreshTokenService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final JwtTokenProvider jwtTokenProvider;
    private final RefreshTokenService refreshTokenService;

    @Autowired
    public AuthController(AuthService authService,
                          JwtTokenProvider jwtTokenProvider,
                          RefreshTokenService refreshTokenService) {
        this.authService = authService;
        this.jwtTokenProvider = jwtTokenProvider;
        this.refreshTokenService = refreshTokenService;
    }

    public AuthController(AuthService authService, JwtTokenProvider jwtTokenProvider) {
        this(authService, jwtTokenProvider, null);
    }

    @PostMapping("/register")
    public ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest request) {
        AuthResponse authResponse = authService.register(request);
        ResponseCookie cookie = buildAuthCookie("access_token", authResponse.getToken(), jwtTokenProvider.getExpirationMs() / 1000);
        ResponseEntity.BodyBuilder builder = ResponseEntity.status(HttpStatus.CREATED)
                .header(HttpHeaders.SET_COOKIE, cookie.toString());
        if (authResponse.getRefreshToken() != null && refreshTokenService != null) {
            ResponseCookie refreshCookie = buildAuthCookie("refresh_token", authResponse.getRefreshToken(),
                    refreshTokenService.getRefreshExpirationMs() / 1000);
            builder.header(HttpHeaders.SET_COOKIE, refreshCookie.toString());
        }
        return builder.body(authResponse);
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        AuthResponse authResponse = authService.login(request);
        ResponseCookie cookie = buildAuthCookie("access_token", authResponse.getToken(), jwtTokenProvider.getExpirationMs() / 1000);
        ResponseEntity.BodyBuilder builder = ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookie.toString());
        if (authResponse.getRefreshToken() != null && refreshTokenService != null) {
            ResponseCookie refreshCookie = buildAuthCookie("refresh_token", authResponse.getRefreshToken(),
                    refreshTokenService.getRefreshExpirationMs() / 1000);
            builder.header(HttpHeaders.SET_COOKIE, refreshCookie.toString());
        }
        return builder.body(authResponse);
    }

    @PostMapping("/refresh")
    public ResponseEntity<AuthResponse> refresh(
            @RequestBody(required = false) Map<String, String> payload,
            @CookieValue(value = "refresh_token", required = false) String refreshCookieValue) {
        String rawToken = payload != null && payload.get("refreshToken") != null && !payload.get("refreshToken").isBlank()
                ? payload.get("refreshToken")
                : refreshCookieValue;
        AuthResponse authResponse = authService.refresh(rawToken);
        ResponseCookie cookie = buildAuthCookie("access_token", authResponse.getToken(), jwtTokenProvider.getExpirationMs() / 1000);
        ResponseEntity.BodyBuilder builder = ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookie.toString());
        if (authResponse.getRefreshToken() != null && refreshTokenService != null) {
            ResponseCookie newRefreshCookie = buildAuthCookie("refresh_token", authResponse.getRefreshToken(),
                    refreshTokenService.getRefreshExpirationMs() / 1000);
            builder.header(HttpHeaders.SET_COOKIE, newRefreshCookie.toString());
        }
        return builder.body(authResponse);
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(
            @RequestBody(required = false) Map<String, String> payload,
            @CookieValue(value = "refresh_token", required = false) String refreshCookieValue) {
        String rawToken = payload != null && payload.get("refreshToken") != null && !payload.get("refreshToken").isBlank()
                ? payload.get("refreshToken")
                : refreshCookieValue;
        authService.logout(rawToken);
        ResponseCookie clearAccess = buildAuthCookie("access_token", "", 0);
        ResponseCookie clearRefresh = buildAuthCookie("refresh_token", "", 0);
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, clearAccess.toString())
                .header(HttpHeaders.SET_COOKIE, clearRefresh.toString())
                .build();
    }

    @PostMapping("/logout-all")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Map<String, Object>> logoutAll(@AuthenticationPrincipal UserPrincipal principal) {
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        int revoked = authService.logoutAll(principal.getId());
        ResponseCookie clearAccess = buildAuthCookie("access_token", "", 0);
        ResponseCookie clearRefresh = buildAuthCookie("refresh_token", "", 0);
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, clearAccess.toString())
                .header(HttpHeaders.SET_COOKIE, clearRefresh.toString())
                .body(Map.of("revokedSessions", revoked));
    }

    @GetMapping("/me")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<UserResponse> getCurrentUser(@AuthenticationPrincipal UserPrincipal principal) {
        if (principal == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        UserResponse response = authService.getCurrentUser(principal.getId());
        return ResponseEntity.ok(response);
    }

    private ResponseCookie buildAuthCookie(String name, String token, long maxAgeSeconds) {
        return ResponseCookie.from(name, token)
                .httpOnly(true)
                .path("/")
                .maxAge(maxAgeSeconds)
                .sameSite("Lax")
                .build();
    }
}

package com.virtualca.config;

import com.virtualca.security.JwtTokenProvider;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SecurityConfigTest {

    private final JwtTokenProvider jwtTokenProvider =
            new JwtTokenProvider("test_secret_key_that_is_at_least_32_bytes_long", 60000);

    @Test
    void corsConfiguration_allowsLocalhostAndConfiguredFrontendOrigin() {
        SecurityConfig config = new SecurityConfig(jwtTokenProvider, "https://virtual-ca.onrender.com/");
        CorsConfigurationSource source = config.corsConfigurationSource();
        CorsConfiguration cors = source.getCorsConfiguration(new MockHttpServletRequest("OPTIONS", "/api/auth/login"));

        assertNotNull(cors);
        assertEquals(List.of(
                "http://localhost:5173",
                "http://127.0.0.1:5173",
                "https://virtual-ca.onrender.com"
        ), cors.getAllowedOrigins());
        assertTrue(Boolean.TRUE.equals(cors.getAllowCredentials()));
        assertTrue(cors.getAllowedHeaders().containsAll(List.of("Authorization", "Content-Type", "X-Org-Id")));
        assertTrue(cors.getAllowedMethods().containsAll(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS")));
    }

    @Test
    void corsConfiguration_ignoresWildcardOrigin() {
        SecurityConfig config = new SecurityConfig(jwtTokenProvider, "*, https://app.onrender.com");
        CorsConfigurationSource source = config.corsConfigurationSource();
        CorsConfiguration cors = source.getCorsConfiguration(new MockHttpServletRequest("GET", "/api/accounting/accounts"));

        assertNotNull(cors);
        assertFalse(cors.getAllowedOrigins().contains("*"));
        assertTrue(cors.getAllowedOrigins().contains("https://app.onrender.com"));
        assertTrue(cors.getAllowedOrigins().contains("http://localhost:5173"));
    }
}

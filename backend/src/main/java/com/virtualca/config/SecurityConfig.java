package com.virtualca.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.virtualca.dto.ErrorResponse;
import com.virtualca.security.InMemoryRateLimiterService;
import com.virtualca.security.JwtAuthenticationFilter;
import com.virtualca.security.JwtTokenProvider;
import com.virtualca.security.RateLimitFilter;
import com.virtualca.security.RateLimiterService;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Security configuration for the Virtual CA platform.
 * <p>
 * Configures stateless JWT authentication and authorization.
 * Public endpoints include auth (/api/auth/register, /api/auth/login, /api/auth/refresh, /api/auth/logout),
 * profile-gated OpenAPI documentation, and CORS preflight requests.
 * </p>
 */
@Configuration
@EnableMethodSecurity(prePostEnabled = true)
public class SecurityConfig {

    private final JwtTokenProvider jwtTokenProvider;
    private final String frontendUrl;
    private final RateLimiterService rateLimiterService;
    private final boolean rateLimitEnabled;
    private final int authRateLimitPerMinute;
    private final int exportRateLimitPerMinute;
    private final int reportRateLimitPerMinute;
    private final boolean swaggerPublicAccess;

    @Autowired
    public SecurityConfig(
            JwtTokenProvider jwtTokenProvider,
            @Value("${FRONTEND_URL:}") String frontendUrl,
            ObjectProvider<RateLimiterService> rateLimiterServiceProvider,
            @Value("${app.rate-limit.enabled:true}") boolean rateLimitEnabled,
            @Value("${app.rate-limit.auth-per-minute:30}") int authRateLimitPerMinute,
            @Value("${app.rate-limit.export-per-minute:30}") int exportRateLimitPerMinute,
            @Value("${app.rate-limit.report-per-minute:120}") int reportRateLimitPerMinute,
            @Value("${app.swagger.public-access:}") String swaggerPublicAccessProp,
            @Value("${spring.profiles.active:}") String activeProfiles) {
        this(jwtTokenProvider, frontendUrl,
                rateLimiterServiceProvider != null ? rateLimiterServiceProvider.getIfAvailable(InMemoryRateLimiterService::new) : new InMemoryRateLimiterService(),
                rateLimitEnabled, authRateLimitPerMinute, exportRateLimitPerMinute, reportRateLimitPerMinute,
                swaggerPublicAccessProp, activeProfiles);
    }

    public SecurityConfig(
            JwtTokenProvider jwtTokenProvider,
            String frontendUrl,
            RateLimiterService rateLimiterService,
            boolean rateLimitEnabled,
            int authRateLimitPerMinute,
            int exportRateLimitPerMinute,
            int reportRateLimitPerMinute,
            String swaggerPublicAccessProp,
            String activeProfiles) {
        this.jwtTokenProvider = jwtTokenProvider;
        this.frontendUrl = frontendUrl != null ? frontendUrl : "";
        this.rateLimiterService = rateLimiterService != null ? rateLimiterService : new InMemoryRateLimiterService();
        this.rateLimitEnabled = rateLimitEnabled;
        this.authRateLimitPerMinute = authRateLimitPerMinute;
        this.exportRateLimitPerMinute = exportRateLimitPerMinute;
        this.reportRateLimitPerMinute = reportRateLimitPerMinute;
        boolean isProd = activeProfiles != null && Arrays.stream(activeProfiles.split(","))
                .map(String::trim)
                .anyMatch("prod"::equalsIgnoreCase);
        if (swaggerPublicAccessProp != null && !swaggerPublicAccessProp.isBlank()) {
            this.swaggerPublicAccess = Boolean.parseBoolean(swaggerPublicAccessProp.trim());
        } else {
            this.swaggerPublicAccess = !isProd;
        }
    }

    public SecurityConfig(JwtTokenProvider jwtTokenProvider, String frontendUrl) {
        this(jwtTokenProvider, frontendUrl, new InMemoryRateLimiterService(), false, 30, 30, 120, "true", "");
    }

    public SecurityConfig(JwtTokenProvider jwtTokenProvider) {
        this(jwtTokenProvider, "");
    }

    public boolean isSwaggerPublicAccess() {
        return swaggerPublicAccess;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        ObjectMapper objectMapper = new ObjectMapper()
                .registerModule(new JavaTimeModule())
                .disable(com.fasterxml.jackson.databind.SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

        RateLimitFilter rateLimitFilter = new RateLimitFilter(
                rateLimiterService, objectMapper, rateLimitEnabled,
                authRateLimitPerMinute, exportRateLimitPerMinute, reportRateLimitPerMinute);

        http.cors(Customizer.withDefaults())
            .csrf(csrf -> csrf.disable())
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> {
                auth.requestMatchers(HttpMethod.OPTIONS, "/**").permitAll();
                auth.requestMatchers("/api/auth/register", "/api/auth/login", "/api/auth/refresh", "/api/auth/logout").permitAll();
                if (swaggerPublicAccess) {
                    auth.requestMatchers("/swagger-ui.html", "/v3/api-docs/**", "/swagger-ui/**").permitAll();
                } else {
                    auth.requestMatchers("/swagger-ui.html", "/v3/api-docs/**", "/swagger-ui/**").authenticated();
                }
                auth.anyRequest().authenticated();
            })
            .addFilterBefore(rateLimitFilter, UsernamePasswordAuthenticationFilter.class)
            .addFilterBefore(new JwtAuthenticationFilter(jwtTokenProvider), UsernamePasswordAuthenticationFilter.class)
            .exceptionHandling(ex -> ex
                .authenticationEntryPoint((request, response, authException) -> {
                    response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                    response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                    ErrorResponse err = new ErrorResponse(401, "Unauthorized", "Full authentication is required to access this resource");
                    response.getWriter().write(objectMapper.writeValueAsString(err));
                })
                .accessDeniedHandler((request, response, accessDeniedException) -> {
                    response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                    response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                    ErrorResponse err = new ErrorResponse(403, "Forbidden", "Access denied: insufficient permissions or organization mismatch");
                    response.getWriter().write(objectMapper.writeValueAsString(err));
                })
            );
        return http.build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        List<String> allowedOrigins = new ArrayList<>(List.of("http://localhost:5173", "http://127.0.0.1:5173"));
        if (!frontendUrl.isBlank()) {
            for (String origin : frontendUrl.split(",")) {
                String trimmed = origin.trim().replaceAll("/+$", "");
                if (!trimmed.isEmpty() && !"*".equals(trimmed) && !allowedOrigins.contains(trimmed)) {
                    allowedOrigins.add(trimmed);
                }
            }
        }
        configuration.setAllowedOrigins(allowedOrigins);
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS", "HEAD"));
        configuration.setAllowedHeaders(List.of("Authorization", "Content-Type", "X-Org-Id", "Accept", "Origin"));
        configuration.setExposedHeaders(List.of("Authorization", "X-Org-Id", "Set-Cookie"));
        configuration.setAllowCredentials(true);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }
}

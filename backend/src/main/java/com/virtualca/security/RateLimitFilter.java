package com.virtualca.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.virtualca.dto.ErrorResponse;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Servlet filter enforcing configurable per-minute rate limits on authentication,
 * export, and heavy reporting endpoints. Uses {@link HttpServletRequest#getRemoteAddr()}
 * directly (does not blindly trust spoofable forwarding headers) plus the request's
 * organizationId query parameter where available.
 */
public class RateLimitFilter extends OncePerRequestFilter {

    private final RateLimiterService rateLimiter;
    private final ObjectMapper objectMapper;
    private final boolean enabled;
    private final int authPerMinute;
    private final int exportPerMinute;
    private final int reportPerMinute;

    public RateLimitFilter(RateLimiterService rateLimiter,
                           ObjectMapper objectMapper,
                           boolean enabled,
                           int authPerMinute,
                           int exportPerMinute,
                           int reportPerMinute) {
        this.rateLimiter = rateLimiter;
        this.objectMapper = objectMapper;
        this.enabled = enabled;
        this.authPerMinute = authPerMinute;
        this.exportPerMinute = exportPerMinute;
        this.reportPerMinute = reportPerMinute;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        if (!enabled) {
            filterChain.doFilter(request, response);
            return;
        }

        String path = request.getRequestURI();
        String bucket = null;
        int limit = 0;

        if ("/api/auth/login".equals(path) || "/api/auth/register".equals(path) || "/api/auth/refresh".equals(path)) {
            bucket = "auth:" + path + ":" + safeAddr(request);
            limit = authPerMinute;
        } else if (path != null && path.contains("/export")) {
            bucket = "export:" + scopeKey(request);
            limit = exportPerMinute;
        } else if (path != null && (path.startsWith("/api/accounting/reports/")
                || path.startsWith("/api/ar-ap/reports/")
                || path.startsWith("/api/banking/reports/"))) {
            bucket = "report:" + scopeKey(request);
            limit = reportPerMinute;
        }

        if (bucket != null) {
            RateLimiterService.Decision decision = rateLimiter.tryAcquire(bucket, limit);
            if (!decision.allowed()) {
                response.setStatus(429);
                response.setHeader("Retry-After", String.valueOf(decision.retryAfterSeconds()));
                response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                ErrorResponse err = new ErrorResponse(429, "Too Many Requests",
                        "Rate limit exceeded. Please retry after " + decision.retryAfterSeconds() + " seconds.");
                response.getWriter().write(objectMapper.writeValueAsString(err));
                return;
            }
        }

        filterChain.doFilter(request, response);
    }

    private String safeAddr(HttpServletRequest request) {
        String addr = request.getRemoteAddr();
        return addr != null ? addr : "unknown";
    }

    private String scopeKey(HttpServletRequest request) {
        String orgId = request.getParameter("organizationId");
        return safeAddr(request) + ":" + (orgId != null && !orgId.isBlank() ? orgId : "none");
    }
}

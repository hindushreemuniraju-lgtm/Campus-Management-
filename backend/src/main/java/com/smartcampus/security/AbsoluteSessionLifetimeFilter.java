package com.smartcampus.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartcampus.common.api.ApiError;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Enforces a hard upper bound (absolute session lifetime) on authenticated HTTP sessions,
 * independent of sliding inactivity timeouts.
 */
public class AbsoluteSessionLifetimeFilter extends OncePerRequestFilter {

    public static final String SESSION_CREATED_AT_ATTR = "SMARTCAMPUS_SESSION_CREATED_AT";

    private final Clock clock;
    private final Duration maxLifetime;
    private final ObjectMapper objectMapper;

    public AbsoluteSessionLifetimeFilter(Clock clock, Duration maxLifetime, ObjectMapper objectMapper) {
        this.clock = clock;
        this.maxLifetime = maxLifetime;
        this.objectMapper = objectMapper;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        HttpSession session = request.getSession(false);
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();

        if (session != null && auth != null && auth.isAuthenticated()) {
            Object createdAttr = session.getAttribute(SESSION_CREATED_AT_ATTR);
            Instant now = clock.instant();
            if (createdAttr instanceof Instant createdAt) {
                if (!now.isBefore(createdAt.plus(maxLifetime))) {
                    session.invalidate();
                    SecurityContextHolder.clearContext();
                    response.setStatus(HttpStatus.UNAUTHORIZED.value());
                    response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                    ApiError err = ApiError.of(
                            "SESSION_EXPIRED",
                            "Session maximum lifetime exceeded. Please sign in again.",
                            List.of(),
                            now
                    );
                    objectMapper.writeValue(response.getOutputStream(), err);
                    return;
                }
            } else {
                session.setAttribute(SESSION_CREATED_AT_ATTR, now);
            }
        }

        filterChain.doFilter(request, response);
    }
}

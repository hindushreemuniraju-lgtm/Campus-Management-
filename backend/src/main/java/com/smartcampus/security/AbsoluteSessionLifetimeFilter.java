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
 * Enforces both:
 * 1. Hard upper bound (absolute session lifetime) on authenticated HTTP sessions.
 * 2. True user inactivity timeout that is NOT artificially extended by background
 *    notification polling (/api/v1/notifications/unread-count) or session-status checks.
 */
public class AbsoluteSessionLifetimeFilter extends OncePerRequestFilter {

    public static final String SESSION_CREATED_AT_ATTR = "SMARTCAMPUS_SESSION_CREATED_AT";
    public static final String LAST_USER_ACTIVITY_ATTR = "SMARTCAMPUS_LAST_USER_ACTIVITY_AT";

    private final Clock clock;
    private final Duration maxLifetime;
    private final Duration inactivityTimeout;
    private final ObjectMapper objectMapper;

    public AbsoluteSessionLifetimeFilter(Clock clock, Duration maxLifetime, ObjectMapper objectMapper) {
        this(clock, maxLifetime, Duration.ofMinutes(60), objectMapper);
    }

    public AbsoluteSessionLifetimeFilter(
            Clock clock,
            Duration maxLifetime,
            Duration inactivityTimeout,
            ObjectMapper objectMapper
    ) {
        this.clock = clock;
        this.maxLifetime = maxLifetime;
        this.inactivityTimeout = inactivityTimeout;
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
            Instant now = clock.instant();
            Object createdAttr = session.getAttribute(SESSION_CREATED_AT_ATTR);
            if (createdAttr instanceof Instant createdAt) {
                if (!now.isBefore(createdAt.plus(maxLifetime))) {
                    rejectExpired(session, response, now, "Session maximum lifetime exceeded. Please sign in again.");
                    return;
                }
            } else {
                session.setAttribute(SESSION_CREATED_AT_ATTR, now);
            }

            Object lastActivityAttr = session.getAttribute(LAST_USER_ACTIVITY_ATTR);
            if (lastActivityAttr instanceof Instant lastActivity) {
                if (!now.isBefore(lastActivity.plus(inactivityTimeout))) {
                    rejectExpired(session, response, now, "Session expired due to inactivity. Please sign in again.");
                    return;
                }
            }
            if (!isBackgroundPollingRequest(request.getRequestURI())) {
                session.setAttribute(LAST_USER_ACTIVITY_ATTR, now);
            }
        }

        filterChain.doFilter(request, response);
    }

    private boolean isBackgroundPollingRequest(String uri) {
        if (uri == null) return false;
        return uri.endsWith("/api/v1/notifications/unread-count")
                || uri.endsWith("/api/v1/auth/session-status");
    }

    private void rejectExpired(HttpSession session, HttpServletResponse response, Instant now, String message)
            throws IOException {
        session.invalidate();
        SecurityContextHolder.clearContext();
        response.setStatus(HttpStatus.UNAUTHORIZED.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        ApiError err = ApiError.of("SESSION_EXPIRED", message, List.of(), now);
        objectMapper.writeValue(response.getOutputStream(), err);
    }
}

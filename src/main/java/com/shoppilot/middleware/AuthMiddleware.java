package com.shoppilot.middleware;

import com.shoppilot.enums.UserRole;
import com.shoppilot.service.AuthService;
import com.shoppilot.service.AuthService.UserProfile;
import com.shoppilot.service.ForbiddenException;
import com.shoppilot.service.UnauthorizedException;
import io.javalin.http.Context;

import java.util.Optional;

/**
 * Resolves the current session cookie and enforces authentication and role checks on protected routes.
 */
public class AuthMiddleware {

    public static final String SESSION_COOKIE_NAME = "SHOPPILOT_SESSION";
    public static final String CURRENT_USER_ATTR = "currentUser";

    private final AuthService authService;

    public AuthMiddleware(AuthService authService) {
        this.authService = authService;
    }

    /**
     * Attaches the authenticated UserProfile to the request context if a valid session cookie exists.
     */
    public void resolveSession(Context ctx) {
        String sessionId = ctx.cookie(SESSION_COOKIE_NAME);
        if (sessionId == null || sessionId.isBlank()) {
            return;
        }

        Optional<UserProfile> user = authService.authenticateSession(sessionId);
        if (user.isPresent()) {
            ctx.attribute(CURRENT_USER_ATTR, user.get());
        } else {
            ctx.removeCookie(SESSION_COOKIE_NAME, "/");
        }
    }

    /**
     * Rejects unauthenticated requests with HTTP 401.
     */
    public void requireAuthenticated(Context ctx) {
        UserProfile currentUser = ctx.attribute(CURRENT_USER_ATTR);
        if (currentUser == null) {
            throw new UnauthorizedException("Authentication required.");
        }
    }

    /**
     * Rejects unauthenticated requests with HTTP 401 and non-customer users with HTTP 403.
     */
    public void requireCustomer(Context ctx) {
        UserProfile currentUser = ctx.attribute(CURRENT_USER_ATTR);
        if (currentUser == null) {
            throw new UnauthorizedException("Authentication required.");
        }
        if (currentUser.role() != UserRole.CUSTOMER) {
            throw new ForbiddenException("Customer access required.");
        }
    }

    /**
     * Rejects unauthenticated requests with HTTP 401 and non-admin users with HTTP 403.
     */
    public void requireAdmin(Context ctx) {
        UserProfile currentUser = ctx.attribute(CURRENT_USER_ATTR);
        if (currentUser == null) {
            throw new UnauthorizedException("Authentication required.");
        }
        if (currentUser.role() != UserRole.ADMIN) {
            throw new ForbiddenException("Admin access required.");
        }
    }
}

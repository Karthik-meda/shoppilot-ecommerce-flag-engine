package com.shoppilot.middleware;

import com.shoppilot.enums.UserRole;
import com.shoppilot.http.HttpContext;
import com.shoppilot.service.AuthService;
import com.shoppilot.service.AuthService.UserProfile;
import com.shoppilot.service.ForbiddenException;
import com.shoppilot.service.UnauthorizedException;

import java.util.Optional;

public class AuthMiddleware {

    public static final String SESSION_COOKIE_NAME = "SHOPPILOT_SESSION";
    public static final String CURRENT_USER_ATTR = "currentUser";

    private final AuthService authService;

    public AuthMiddleware(AuthService authService) {
        this.authService = authService;
    }

    public void resolveSession(HttpContext ctx) {
        String sessionId = ctx.cookie(SESSION_COOKIE_NAME);
        if (sessionId == null || sessionId.isBlank()) {
            return;
        }
        Optional<UserProfile> user = authService.authenticateSession(sessionId);
        if (user.isPresent()) {
            ctx.attribute(CURRENT_USER_ATTR, user.get());
        } else {
            ctx.clearCookie(SESSION_COOKIE_NAME);
        }
    }

    public void requireAuthenticated(HttpContext ctx) {
        UserProfile currentUser = ctx.attribute(CURRENT_USER_ATTR);
        if (currentUser == null) {
            throw new UnauthorizedException("Authentication required.");
        }
    }

    public void requireCustomer(HttpContext ctx) {
        UserProfile currentUser = ctx.attribute(CURRENT_USER_ATTR);
        if (currentUser == null) {
            throw new UnauthorizedException("Authentication required.");
        }
        if (currentUser.role() != UserRole.CUSTOMER) {
            throw new ForbiddenException("Customer access required.");
        }
    }

    public void requireAdmin(HttpContext ctx) {
        UserProfile currentUser = ctx.attribute(CURRENT_USER_ATTR);
        if (currentUser == null) {
            throw new UnauthorizedException("Authentication required.");
        }
        if (currentUser.role() != UserRole.ADMIN) {
            throw new ForbiddenException("Admin access required.");
        }
    }
}

package com.shoppilot.controller;

import com.shoppilot.middleware.AuthMiddleware;
import com.shoppilot.service.AuthService;
import com.shoppilot.service.AuthService.LoginRequest;
import com.shoppilot.service.AuthService.LoginResult;
import com.shoppilot.service.AuthService.RegisterRequest;
import com.shoppilot.service.AuthService.UserProfile;
import com.shoppilot.service.ValidationException;
import io.javalin.Javalin;
import io.javalin.http.Context;
import io.javalin.http.Cookie;
import io.javalin.http.SameSite;

import java.time.Duration;
import java.util.Map;

/**
 * REST endpoints for customer registration, login, logout, and current-user inspection.
 */
public class AuthController {

    private final AuthService authService;
    private final int sessionTtlSeconds;

    public AuthController(AuthService authService, Duration sessionTtl) {
        this.authService = authService;
        this.sessionTtlSeconds = (int) sessionTtl.toSeconds();
    }

    public void registerRoutes(Javalin app) {
        app.post("/api/auth/register", this::register);
        app.post("/api/auth/login", this::login);
        app.post("/api/auth/logout", this::logout);
        app.get("/api/auth/me", this::me);
    }

    private void register(Context ctx) {
        if (ctx.body().isBlank()) {
            throw new ValidationException("Request body is required.");
        }
        RegisterRequest request = ctx.bodyAsClass(RegisterRequest.class);
        UserProfile created = authService.registerCustomer(request);
        ctx.status(201).json(created);
    }

    private void login(Context ctx) {
        if (ctx.body().isBlank()) {
            throw new ValidationException("Request body is required.");
        }
        LoginRequest request = ctx.bodyAsClass(LoginRequest.class);
        LoginResult result = authService.login(request);

        boolean secureCookie = isHttpsRequest(ctx);
        Cookie sessionCookie = new Cookie(
                AuthMiddleware.SESSION_COOKIE_NAME,
                result.session().getSessionId(),
                "/",
                sessionTtlSeconds,
                secureCookie,
                0,
                true,
                null,
                null,
                SameSite.LAX
        );
        ctx.cookie(sessionCookie);
        ctx.status(200).json(result.user());
    }

    private void logout(Context ctx) {
        String sessionId = ctx.cookie(AuthMiddleware.SESSION_COOKIE_NAME);
        authService.logout(sessionId);
        ctx.removeCookie(AuthMiddleware.SESSION_COOKIE_NAME, "/");
        ctx.status(200).json(Map.of("message", "Logged out successfully."));
    }

    private void me(Context ctx) {
        UserProfile currentUser = ctx.attribute(AuthMiddleware.CURRENT_USER_ATTR);
        ctx.status(200).json(currentUser);
    }

    private static boolean isHttpsRequest(Context ctx) {
        return "https".equalsIgnoreCase(ctx.scheme())
                || "https".equalsIgnoreCase(ctx.header("X-Forwarded-Proto"));
    }
}

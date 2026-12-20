package com.shoppilot.controller;

import com.shoppilot.http.HttpContext;
import com.shoppilot.http.SimpleHttpServer;
import com.shoppilot.middleware.AuthMiddleware;
import com.shoppilot.service.AuthService;
import com.shoppilot.service.AuthService.LoginResult;
import com.shoppilot.service.AuthService.UserProfile;
import com.shoppilot.util.JsonUtil;

import java.io.IOException;
import java.time.Duration;
import java.util.Map;

public class AuthController {

    private final AuthService authService;
    private final int sessionTtlSeconds;

    public AuthController(AuthService authService, Duration sessionTtl) {
        this.authService = authService;
        this.sessionTtlSeconds = (int) sessionTtl.toSeconds();
    }

    public void registerRoutes(SimpleHttpServer server) {
        server.post("/api/auth/register", this::register);
        server.post("/api/auth/login", this::login);
        server.post("/api/auth/logout", this::logout);
        server.get("/api/auth/me", this::me);
    }

    private void register(HttpContext ctx) throws IOException {
        Map<String, Object> body = ctx.bodyAsMap();
        UserProfile created = authService.registerCustomer(
                JsonUtil.asString(body.get("displayName")),
                JsonUtil.asString(body.get("emailOrUserId")),
                JsonUtil.asString(body.get("password")),
                JsonUtil.asString(body.get("city"))
        );
        ctx.status(201).json(created.toMap());
    }

    private void login(HttpContext ctx) throws IOException {
        Map<String, Object> body = ctx.bodyAsMap();
        LoginResult result = authService.login(
                JsonUtil.asString(body.get("emailOrUserId")),
                JsonUtil.asString(body.get("password"))
        );
        ctx.setCookie(
                AuthMiddleware.SESSION_COOKIE_NAME,
                result.session().getSessionId(),
                sessionTtlSeconds,
                true,
                ctx.isHttps()
        );
        ctx.status(200).json(result.user().toMap());
    }

    private void logout(HttpContext ctx) throws IOException {
        authService.logout(ctx.cookie(AuthMiddleware.SESSION_COOKIE_NAME));
        ctx.clearCookie(AuthMiddleware.SESSION_COOKIE_NAME);
        ctx.status(200).json(Map.of("message", "Logged out successfully."));
    }

    private void me(HttpContext ctx) throws IOException {
        UserProfile currentUser = ctx.attribute(AuthMiddleware.CURRENT_USER_ATTR);
        ctx.status(200).json(currentUser.toMap());
    }
}

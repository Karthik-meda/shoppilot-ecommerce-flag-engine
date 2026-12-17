package com.shoppilot.service;

import com.shoppilot.config.AppConfig;
import com.shoppilot.enums.UserRole;
import com.shoppilot.model.User;
import com.shoppilot.repository.JsonSessionRepository;
import com.shoppilot.repository.JsonUserRepository;
import com.shoppilot.service.AuthService.LoginRequest;
import com.shoppilot.service.AuthService.LoginResult;
import com.shoppilot.service.AuthService.RegisterRequest;
import com.shoppilot.service.AuthService.UserProfile;
import com.shoppilot.util.JsonFileStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AuthServiceTest {

    @TempDir
    Path tempDir;

    private JsonUserRepository userRepository;
    private JsonSessionRepository sessionRepository;
    private AuthService authService;

    @BeforeEach
    void setUp() {
        JsonFileStore store = new JsonFileStore(AppConfig.createObjectMapper());
        userRepository = new JsonUserRepository(tempDir, store);
        sessionRepository = new JsonSessionRepository(tempDir, store);
        authService = new AuthService(userRepository, sessionRepository, Duration.ofHours(1));
    }

    @Test
    void registerCustomer_hashesPasswordAndRejectsDuplicates() {
        UserProfile created = authService.registerCustomer(new RegisterRequest(
                "Aarav", "aarav@example.com", "secret123", "Hyderabad"
        ));

        assertEquals(UserRole.CUSTOMER, created.role());
        assertNull(created.membershipType());

        User persisted = userRepository.findByEmailOrUserId("AARAV@example.com").orElseThrow();
        assertNotEquals("secret123", persisted.getPasswordHash());
        assertTrue(persisted.getPasswordHash().startsWith("$2"));

        assertThrows(ConflictException.class, () -> authService.registerCustomer(
                new RegisterRequest("Aarav Clone", "aarav@example.com", "secret123", null)
        ));
    }

    @Test
    void loginAndLogout_persistsAndInvalidatesSession() {
        authService.registerCustomer(new RegisterRequest(
                "Priya", "priya@example.com", "pass1234", "Bengaluru"
        ));

        LoginResult result = authService.login(new LoginRequest("priya@example.com", "pass1234"));
        String sessionId = result.session().getSessionId();

        // Simulate server restart with new repositories reading the same directory.
        JsonFileStore store = new JsonFileStore(AppConfig.createObjectMapper());
        AuthService restartedService = new AuthService(
                new JsonUserRepository(tempDir, store),
                new JsonSessionRepository(tempDir, store),
                Duration.ofHours(1)
        );

        Optional<UserProfile> authenticated = restartedService.authenticateSession(sessionId);
        assertTrue(authenticated.isPresent());
        assertEquals("Priya", authenticated.get().displayName());

        restartedService.logout(sessionId);
        assertTrue(restartedService.authenticateSession(sessionId).isEmpty());
    }

    @Test
    void authenticateSession_rejectsExpiredSessions() {
        Instant start = Instant.parse("2026-12-17T10:00:00Z");
        AuthService shortLivedAuth = new AuthService(
                userRepository,
                sessionRepository,
                Duration.ofMinutes(30),
                Clock.fixed(start, ZoneOffset.UTC)
        );

        shortLivedAuth.registerCustomer(new RegisterRequest(
                "Kiran", "kiran@example.com", "pass1234", null
        ));
        LoginResult login = shortLivedAuth.login(new LoginRequest("kiran@example.com", "pass1234"));

        AuthService afterExpiryAuth = new AuthService(
                userRepository,
                sessionRepository,
                Duration.ofMinutes(30),
                Clock.fixed(start.plus(Duration.ofMinutes(31)), ZoneOffset.UTC)
        );

        assertTrue(afterExpiryAuth.authenticateSession(login.session().getSessionId()).isEmpty());
    }

    @Test
    void ensureDefaultAdmin_seedsOnceWithAdminRole() {
        authService.ensureDefaultAdmin("admin@shoppilot.local", "Admin@123");
        authService.ensureDefaultAdmin("admin@shoppilot.local", "Admin@123");

        assertEquals(1, userRepository.findAll().size());
        LoginResult adminLogin = authService.login(new LoginRequest("admin@shoppilot.local", "Admin@123"));
        assertEquals(UserRole.ADMIN, adminLogin.user().role());

        assertThrows(UnauthorizedException.class, () -> authService.login(
                new LoginRequest("admin@shoppilot.local", "wrong-password")
        ));
    }
}

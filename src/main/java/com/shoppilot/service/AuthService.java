package com.shoppilot.service;

import com.shoppilot.enums.UserRole;
import com.shoppilot.model.Session;
import com.shoppilot.model.User;
import com.shoppilot.repository.SessionRepository;
import com.shoppilot.repository.UserRepository;
import com.shoppilot.util.PasswordUtil;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Optional;
import java.util.UUID;

/**
 * Business logic for customer registration, seeded admin setup, login, logout, and session validation.
 */
public class AuthService {

    /** Minimum password length enforced at registration. */
    private static final int MIN_PASSWORD_LENGTH = 6;

    /** Request body for public customer registration. */
    public record RegisterRequest(
            String displayName,
            String emailOrUserId,
            String password,
            String city
    ) {
    }

    /** Request body for login. */
    public record LoginRequest(String emailOrUserId, String password) {
    }

    /** Safe public representation of a user without passwordHash. */
    public record UserProfile(
            String id,
            String displayName,
            String emailOrUserId,
            UserRole role,
            String membershipType,
            String city,
            String createdAt,
            boolean active
    ) {
        public static UserProfile from(User user) {
            return new UserProfile(
                    user.getId(),
                    user.getDisplayName(),
                    user.getEmailOrUserId(),
                    user.getRole(),
                    user.getMembershipType(),
                    user.getCity(),
                    user.getCreatedAt(),
                    user.isActive()
            );
        }
    }

    /** Result returned on successful authentication. */
    public record LoginResult(Session session, UserProfile user) {
    }

    private final UserRepository userRepository;
    private final SessionRepository sessionRepository;
    private final Duration sessionTtl;
    private final Clock clock;
    private final SecureRandom secureRandom = new SecureRandom();

    public AuthService(
            UserRepository userRepository,
            SessionRepository sessionRepository,
            Duration sessionTtl
    ) {
        this(userRepository, sessionRepository, sessionTtl, Clock.systemUTC());
    }

    public AuthService(
            UserRepository userRepository,
            SessionRepository sessionRepository,
            Duration sessionTtl,
            Clock clock
    ) {
        this.userRepository = userRepository;
        this.sessionRepository = sessionRepository;
        this.sessionTtl = sessionTtl;
        this.clock = clock;
    }

    /**
     * Seeds a default administrator if no admin user exists yet.
     */
    public void ensureDefaultAdmin(String adminEmailOrUserId, String adminPassword) {
        boolean adminExists = userRepository.findAll().stream()
                .anyMatch(user -> user.getRole() == UserRole.ADMIN);
        if (adminExists) {
            return;
        }

        String id = "admin-1";
        String now = clock.instant().toString();
        User admin = new User(
                id,
                "ShopPilot Admin",
                adminEmailOrUserId,
                PasswordUtil.hashPassword(adminPassword),
                UserRole.ADMIN,
                null,
                null,
                now,
                true
        );
        userRepository.save(admin);
    }

    /**
     * Registers a new customer account. Always assigns CUSTOMER role and no self-granted membership.
     */
    public UserProfile registerCustomer(RegisterRequest request) {
        if (request == null) {
            throw new ValidationException("Registration payload is required.");
        }
        if (request.displayName() == null || request.displayName().isBlank()) {
            throw new ValidationException("Display name is required.");
        }
        if (request.emailOrUserId() == null || request.emailOrUserId().isBlank()) {
            throw new ValidationException("Email or user ID is required.");
        }
        if (request.password() == null || request.password().length() < MIN_PASSWORD_LENGTH) {
            throw new ValidationException(
                    "Password must be at least " + MIN_PASSWORD_LENGTH + " characters."
            );
        }

        String loginKey = request.emailOrUserId().trim();
        if (userRepository.findByEmailOrUserId(loginKey).isPresent()) {
            throw new ConflictException("An account with this email or user ID already exists.");
        }

        String id = "cust-" + UUID.randomUUID().toString().substring(0, 8);
        String now = clock.instant().toString();
        User customer = new User(
                id,
                request.displayName(),
                loginKey,
                PasswordUtil.hashPassword(request.password()),
                UserRole.CUSTOMER,
                null,
                request.city(),
                now,
                true
        );

        userRepository.save(customer);
        return UserProfile.from(customer);
    }

    /**
     * Verifies credentials and creates a persistent server-side session.
     */
    public LoginResult login(LoginRequest request) {
        if (request == null
                || request.emailOrUserId() == null || request.emailOrUserId().isBlank()
                || request.password() == null || request.password().isEmpty()) {
            throw new ValidationException("Email/user ID and password are required.");
        }

        User user = userRepository.findByEmailOrUserId(request.emailOrUserId().trim())
                .orElseThrow(() -> new UnauthorizedException("Invalid email/user ID or password."));

        if (!user.isActive() || !PasswordUtil.verifyPassword(request.password(), user.getPasswordHash())) {
            throw new UnauthorizedException("Invalid email/user ID or password.");
        }

        Instant now = clock.instant();
        Instant expiresAt = now.plus(sessionTtl);
        Session session = new Session(
                generateSessionToken(),
                user.getId(),
                now.toString(),
                expiresAt.toString()
        );
        sessionRepository.save(session);

        return new LoginResult(session, UserProfile.from(user));
    }

    /**
     * Resolves an authenticated, active user for a valid unexpired session token.
     */
    public Optional<UserProfile> authenticateSession(String sessionId) {
        if (sessionId == null || sessionId.isBlank()) {
            return Optional.empty();
        }

        Optional<Session> sessionOpt = sessionRepository.findById(sessionId);
        if (sessionOpt.isEmpty()) {
            return Optional.empty();
        }

        Session session = sessionOpt.get();
        Instant now = clock.instant();
        if (session.isExpiredAt(now)) {
            sessionRepository.deleteById(session.getSessionId());
            return Optional.empty();
        }

        Optional<User> userOpt = userRepository.findById(session.getUserId());
        if (userOpt.isEmpty() || !userOpt.get().isActive()) {
            sessionRepository.deleteById(session.getSessionId());
            return Optional.empty();
        }

        return Optional.of(UserProfile.from(userOpt.get()));
    }

    /**
     * Invalidates a server-side session on logout.
     */
    public void logout(String sessionId) {
        if (sessionId != null && !sessionId.isBlank()) {
            sessionRepository.deleteById(sessionId);
        }
    }

    private String generateSessionToken() {
        byte[] bytes = new byte[32];
        secureRandom.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}

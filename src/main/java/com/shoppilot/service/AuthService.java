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
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public class AuthService {

    private static final int MIN_PASSWORD_LENGTH = 6;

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

        public Map<String, Object> toMap() {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("id", id);
            map.put("displayName", displayName);
            map.put("emailOrUserId", emailOrUserId);
            map.put("role", role.name());
            map.put("membershipType", membershipType);
            map.put("city", city);
            map.put("createdAt", createdAt);
            map.put("active", active);
            return map;
        }
    }

    public record LoginResult(Session session, UserProfile user) {
    }

    private final UserRepository userRepository;
    private final SessionRepository sessionRepository;
    private final Duration sessionTtl;
    private final Clock clock;
    private final SecureRandom secureRandom = new SecureRandom();

    public AuthService(UserRepository userRepository, SessionRepository sessionRepository, Duration sessionTtl) {
        this(userRepository, sessionRepository, sessionTtl, Clock.systemUTC());
    }

    public AuthService(UserRepository userRepository, SessionRepository sessionRepository, Duration sessionTtl, Clock clock) {
        this.userRepository = userRepository;
        this.sessionRepository = sessionRepository;
        this.sessionTtl = sessionTtl;
        this.clock = clock;
    }

    public void ensureDefaultAdmin(String adminId, String adminPassword) {
        Optional<User> existingAdmin = userRepository.findAll().stream()
                .filter(u -> u.getRole() == UserRole.ADMIN)
                .findFirst();

        if (existingAdmin.isPresent()) {
            User admin = existingAdmin.get();
            if (!admin.getPasswordHash().startsWith("pbkdf2$")) {
                admin.setPasswordHash(PasswordUtil.hashPassword(adminPassword));
                userRepository.save(admin);
            }
            return;
        }

        User admin = new User(
                "admin-1",
                "ShopPilot Admin",
                adminId,
                PasswordUtil.hashPassword(adminPassword),
                UserRole.ADMIN,
                null,
                null,
                clock.instant().toString(),
                true
        );
        userRepository.save(admin);
    }

    public UserProfile registerCustomer(String displayName, String emailOrUserId, String password, String city) {
        if (displayName == null || displayName.isBlank()) throw new ValidationException("Display name is required.");
        if (emailOrUserId == null || emailOrUserId.isBlank()) throw new ValidationException("Email or user ID is required.");
        if (password == null || password.length() < MIN_PASSWORD_LENGTH) {
            throw new ValidationException("Password must be at least " + MIN_PASSWORD_LENGTH + " characters.");
        }

        String loginKey = emailOrUserId.trim();
        if (userRepository.findByEmailOrUserId(loginKey).isPresent()) {
            throw new ConflictException("An account with this email or user ID already exists.");
        }

        User customer = new User(
                "cust-" + UUID.randomUUID().toString().substring(0, 8),
                displayName,
                loginKey,
                PasswordUtil.hashPassword(password),
                UserRole.CUSTOMER,
                null,
                city,
                clock.instant().toString(),
                true
        );
        userRepository.save(customer);
        return UserProfile.from(customer);
    }

    public LoginResult login(String emailOrUserId, String password) {
        if (emailOrUserId == null || emailOrUserId.isBlank() || password == null || password.isEmpty()) {
            throw new ValidationException("Email/user ID and password are required.");
        }

        User user = userRepository.findByEmailOrUserId(emailOrUserId.trim())
                .orElseThrow(() -> new UnauthorizedException("Invalid email/user ID or password."));

        if (!user.isActive() || !PasswordUtil.verifyPassword(password, user.getPasswordHash())) {
            throw new UnauthorizedException("Invalid email/user ID or password.");
        }

        Instant now = clock.instant();
        Session session = new Session(
                generateSessionToken(),
                user.getId(),
                now.toString(),
                now.plus(sessionTtl).toString()
        );
        sessionRepository.save(session);
        return new LoginResult(session, UserProfile.from(user));
    }

    public Optional<UserProfile> authenticateSession(String sessionId) {
        if (sessionId == null || sessionId.isBlank()) return Optional.empty();
        Optional<Session> sessionOpt = sessionRepository.findById(sessionId);
        if (sessionOpt.isEmpty()) return Optional.empty();

        Session session = sessionOpt.get();
        if (session.isExpiredAt(clock.instant())) {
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

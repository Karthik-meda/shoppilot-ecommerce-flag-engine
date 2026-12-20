import crypto from "node:crypto";
import { UserRole } from "../enums/constants.js";
import { User } from "../models/User.js";
import { ConflictError, UnauthorizedError, ValidationError } from "../utils/errors.js";
import { hashPassword, verifyPassword } from "../utils/password.js";

const MIN_PASSWORD_LENGTH = 6;

export class AuthService {
    constructor(userRepository, sessionRepository, sessionTtlMs, nowFn = () => new Date()) {
        this.userRepository = userRepository;
        this.sessionRepository = sessionRepository;
        this.sessionTtlMs = sessionTtlMs;
        this.nowFn = nowFn;
    }

    ensureDefaultAdmin(adminId, adminPassword) {
        const existingAdmin = this.userRepository.findAll().find((u) => u.role === UserRole.ADMIN);
        if (existingAdmin) {
            // Upgrade legacy BCrypt hash from earlier Java version if present so default admin can still log in.
            if (existingAdmin.passwordHash.startsWith("$2")) {
                existingAdmin.passwordHash = hashPassword(adminPassword);
                this.userRepository.save(existingAdmin);
            }
            return;
        }

        const admin = new User({
            id: "admin-1",
            displayName: "ShopPilot Admin",
            emailOrUserId: adminId,
            passwordHash: hashPassword(adminPassword),
            role: UserRole.ADMIN,
            createdAt: this.nowFn().toISOString(),
            active: true
        });
        this.userRepository.save(admin);
    }

    registerCustomer({ displayName, emailOrUserId, password, city } = {}) {
        if (!displayName || !String(displayName).trim()) {
            throw new ValidationError("Display name is required.");
        }
        if (!emailOrUserId || !String(emailOrUserId).trim()) {
            throw new ValidationError("Email or user ID is required.");
        }
        if (!password || String(password).length < MIN_PASSWORD_LENGTH) {
            throw new ValidationError(`Password must be at least ${MIN_PASSWORD_LENGTH} characters.`);
        }

        const loginKey = String(emailOrUserId).trim();
        if (this.userRepository.findByEmailOrUserId(loginKey)) {
            throw new ConflictError("An account with this email or user ID already exists.");
        }

        const customer = new User({
            id: `cust-${crypto.randomUUID().slice(0, 8)}`,
            displayName,
            emailOrUserId: loginKey,
            passwordHash: hashPassword(String(password)),
            role: UserRole.CUSTOMER,
            membershipType: null,
            city: city || null,
            createdAt: this.nowFn().toISOString(),
            active: true
        });

        this.userRepository.save(customer);
        return customer.toProfile();
    }

    login({ emailOrUserId, password } = {}) {
        if (!emailOrUserId || !String(emailOrUserId).trim() || !password) {
            throw new ValidationError("Email/user ID and password are required.");
        }

        const user = this.userRepository.findByEmailOrUserId(emailOrUserId);
        if (!user || !user.active || !verifyPassword(String(password), user.passwordHash)) {
            throw new UnauthorizedError("Invalid email/user ID or password.");
        }

        const now = this.nowFn();
        const session = {
            sessionId: crypto.randomBytes(32).toString("base64url"),
            userId: user.id,
            createdAt: now.toISOString(),
            expiresAt: new Date(now.getTime() + this.sessionTtlMs).toISOString()
        };
        this.sessionRepository.save(session);

        return { session, user: user.toProfile() };
    }

    authenticateSession(sessionId) {
        if (!sessionId || !String(sessionId).trim()) return null;

        const session = this.sessionRepository.findById(sessionId);
        if (!session) return null;

        if (this.sessionRepository.isExpired(session, this.nowFn())) {
            this.sessionRepository.deleteById(session.sessionId);
            return null;
        }

        const user = this.userRepository.findById(session.userId);
        if (!user || !user.active) {
            this.sessionRepository.deleteById(session.sessionId);
            return null;
        }

        return user.toProfile();
    }

    logout(sessionId) {
        if (sessionId && String(sessionId).trim()) {
            this.sessionRepository.deleteById(sessionId);
        }
    }
}

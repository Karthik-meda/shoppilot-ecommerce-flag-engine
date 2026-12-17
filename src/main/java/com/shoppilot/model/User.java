package com.shoppilot.model;

import com.shoppilot.enums.UserRole;
import com.shoppilot.service.ValidationException;

import java.time.Instant;
import java.util.Objects;

/**
 * Domain entity representing a registered customer or seeded administrator.
 */
public class User {

    private String id;
    private String displayName;
    private String emailOrUserId;
    private String passwordHash;
    private UserRole role;
    private String membershipType;
    private String city;
    private String createdAt;
    private boolean active;

    /** Default constructor required for Jackson deserialization. */
    public User() {
    }

    public User(
            String id,
            String displayName,
            String emailOrUserId,
            String passwordHash,
            UserRole role,
            String membershipType,
            String city,
            String createdAt,
            boolean active
    ) {
        setId(id);
        setDisplayName(displayName);
        setEmailOrUserId(emailOrUserId);
        setPasswordHash(passwordHash);
        setRole(role);
        setMembershipType(membershipType);
        setCity(city);
        this.createdAt = Objects.requireNonNullElseGet(createdAt, () -> Instant.now().toString());
        this.active = active;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        if (id == null || id.isBlank()) {
            throw new ValidationException("User ID is required.");
        }
        this.id = id.trim();
    }

    public String getDisplayName() {
        return displayName;
    }

    public void setDisplayName(String displayName) {
        if (displayName == null || displayName.isBlank()) {
            throw new ValidationException("Display name is required.");
        }
        this.displayName = displayName.trim();
    }

    public String getEmailOrUserId() {
        return emailOrUserId;
    }

    public void setEmailOrUserId(String emailOrUserId) {
        if (emailOrUserId == null || emailOrUserId.isBlank()) {
            throw new ValidationException("Email or user ID is required.");
        }
        this.emailOrUserId = emailOrUserId.trim();
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public void setPasswordHash(String passwordHash) {
        if (passwordHash == null || passwordHash.isBlank()) {
            throw new ValidationException("Password hash is required.");
        }
        this.passwordHash = passwordHash;
    }

    public UserRole getRole() {
        return role;
    }

    public void setRole(UserRole role) {
        if (role == null) {
            throw new ValidationException("User role is required.");
        }
        this.role = role;
    }

    public String getMembershipType() {
        return membershipType;
    }

    public void setMembershipType(String membershipType) {
        this.membershipType = (membershipType == null || membershipType.isBlank())
                ? null
                : membershipType.trim();
    }

    public String getCity() {
        return city;
    }

    public void setCity(String city) {
        this.city = (city == null || city.isBlank()) ? null : city.trim();
    }

    public String getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(String createdAt) {
        this.createdAt = createdAt;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }
}

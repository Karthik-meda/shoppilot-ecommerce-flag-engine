import crypto from "node:crypto";

/**
 * Built-in Node.js salted password hashing (no external bcrypt dependency needed).
 * Stores each hash as "<16-byte hex salt>:<64-byte scrypt hex digest>".
 */
export function hashPassword(rawPassword) {
    const salt = crypto.randomBytes(16).toString("hex");
    const derived = crypto.scryptSync(rawPassword, salt, 64).toString("hex");
    return `${salt}:${derived}`;
}

export function verifyPassword(rawPassword, storedHash) {
    if (!rawPassword || !storedHash || !storedHash.includes(":")) {
        return false;
    }
    const [salt, originalHex] = storedHash.split(":");
    if (!salt || !originalHex) {
        return false;
    }
    const derived = crypto.scryptSync(rawPassword, salt, 64);
    const original = Buffer.from(originalHex, "hex");
    if (derived.length !== original.length) {
        return false;
    }
    return crypto.timingSafeEqual(derived, original);
}

import path from "node:path";

/**
 * Central application configuration loaded from environment variables with safe local defaults.
 */
export class AppConfig {
    constructor(env = process.env) {
        this.port = resolvePort(env.SHOPPILOT_PORT || env.PORT);
        this.dataDir = path.resolve(env.SHOPPILOT_DATA_DIR?.trim() || "data");
        this.frontendDir = path.resolve(env.SHOPPILOT_FRONTEND_DIR?.trim() || "frontend");
        this.defaultAdminId = env.SHOPPILOT_ADMIN_ID?.trim() || "admin@shoppilot.local";
        this.defaultAdminPassword = env.SHOPPILOT_ADMIN_PASSWORD?.trim() || "Admin@123";
        this.sessionTtlMs = resolvePositiveMinutes(env.SHOPPILOT_SESSION_TTL_MINUTES, 1440) * 60 * 1000;
    }
}

function resolvePort(raw) {
    if (!raw || !String(raw).trim()) return 7070;
    const parsed = Number.parseInt(String(raw).trim(), 10);
    if (Number.isInteger(parsed) && parsed >= 1 && parsed <= 65535) {
        return parsed;
    }
    return 7070;
}

function resolvePositiveMinutes(raw, fallback) {
    const parsed = Number.parseInt(String(raw || ""), 10);
    return Number.isInteger(parsed) && parsed > 0 ? parsed : fallback;
}

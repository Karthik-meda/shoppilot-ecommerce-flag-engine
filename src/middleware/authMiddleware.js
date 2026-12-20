import { UserRole } from "../enums/constants.js";
import { ForbiddenError, UnauthorizedError } from "../utils/errors.js";

export const SESSION_COOKIE_NAME = "SHOPPILOT_SESSION";

/**
 * Parses cookie header manually in plain JS (no external cookie-parser package needed).
 */
export function parseCookie(cookieHeader, name) {
    if (!cookieHeader) return null;
    for (const part of cookieHeader.split(";")) {
        const eqIdx = part.indexOf("=");
        if (eqIdx === -1) continue;
        const key = part.slice(0, eqIdx).trim();
        if (key === name) {
            return decodeURIComponent(part.slice(eqIdx + 1).trim());
        }
    }
    return null;
}

export function createAuthMiddleware(authService) {
    return {
        resolveSession(req, res, next) {
            const sessionId = parseCookie(req.headers.cookie, SESSION_COOKIE_NAME);
            req.currentUser = null;
            if (!sessionId) {
                return next();
            }

            const user = authService.authenticateSession(sessionId);
            if (user) {
                req.currentUser = user;
                req.sessionId = sessionId;
            } else {
                res.clearCookie(SESSION_COOKIE_NAME, { path: "/" });
            }
            return next();
        },

        requireAuthenticated(req, _res, next) {
            if (!req.currentUser) {
                return next(new UnauthorizedError("Authentication required."));
            }
            return next();
        },

        requireCustomer(req, _res, next) {
            if (!req.currentUser) {
                return next(new UnauthorizedError("Authentication required."));
            }
            if (req.currentUser.role !== UserRole.CUSTOMER) {
                return next(new ForbiddenError("Customer access required."));
            }
            return next();
        },

        requireAdmin(req, _res, next) {
            if (!req.currentUser) {
                return next(new UnauthorizedError("Authentication required."));
            }
            if (req.currentUser.role !== UserRole.ADMIN) {
                return next(new ForbiddenError("Admin access required."));
            }
            return next();
        }
    };
}

import path from "node:path";
import { BaseJsonRepository } from "./BaseJsonRepository.js";

export class SessionRepository extends BaseJsonRepository {
    constructor(dataDir, jsonStore) {
        super(
            path.join(dataDir, "sessions.json"),
            jsonStore,
            (raw) => raw,
            (session) => session.sessionId
        );
        this.pruneExpired(new Date());
    }

    isExpired(session, now = new Date()) {
        if (!session || !session.expiresAt) return true;
        return now.getTime() >= Date.parse(session.expiresAt);
    }

    pruneExpired(now = new Date()) {
        let removedAny = false;
        for (const [sessionId, session] of this.itemsById.entries()) {
            if (this.isExpired(session, now)) {
                this.itemsById.delete(sessionId);
                removedAny = true;
            }
        }
        if (removedAny) {
            this.persist();
        }
    }
}

import path from "node:path";
import { User } from "../models/User.js";
import { BaseJsonRepository } from "./BaseJsonRepository.js";

export class UserRepository extends BaseJsonRepository {
    constructor(dataDir, jsonStore) {
        super(path.join(dataDir, "users.json"), jsonStore, (raw) => new User(raw));
        this.rebuildLoginIndex();
    }

    reload() {
        super.reload();
        if (this.idByLoginKey) {
            this.rebuildLoginIndex();
        }
    }

    rebuildLoginIndex() {
        this.idByLoginKey = new Map();
        for (const user of this.findAll()) {
            this.idByLoginKey.set(user.emailOrUserId.toLowerCase(), user.id);
        }
    }

    findByEmailOrUserId(emailOrUserId) {
        if (!emailOrUserId || !String(emailOrUserId).trim()) return null;
        const userId = this.idByLoginKey.get(String(emailOrUserId).trim().toLowerCase());
        return userId ? this.findById(userId) : null;
    }

    save(user) {
        this.idByLoginKey.set(user.emailOrUserId.toLowerCase(), user.id);
        return super.save(user);
    }
}

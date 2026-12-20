import path from "node:path";
import { FeatureFlag } from "../models/FeatureFlag.js";
import { BaseJsonRepository } from "./BaseJsonRepository.js";

export class FeatureFlagRepository extends BaseJsonRepository {
    constructor(dataDir, jsonStore) {
        super(path.join(dataDir, "feature-flags.json"), jsonStore, (raw) => new FeatureFlag(raw));
        this.rebuildKeyIndex();
    }

    reload() {
        super.reload();
        if (this.idByKey) {
            this.rebuildKeyIndex();
        }
    }

    rebuildKeyIndex() {
        this.idByKey = new Map();
        for (const flag of this.findAll()) {
            this.idByKey.set(flag.key.toUpperCase(), flag.id);
        }
    }

    findByKey(key) {
        if (!key || !String(key).trim()) return null;
        const id = this.idByKey.get(String(key).trim().toUpperCase());
        return id ? this.findById(id) : null;
    }

    save(flag) {
        this.idByKey.set(flag.key.toUpperCase(), flag.id);
        return super.save(flag);
    }
}

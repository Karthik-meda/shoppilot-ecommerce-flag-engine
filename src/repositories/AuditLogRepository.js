import path from "node:path";
import { BaseJsonRepository } from "./BaseJsonRepository.js";

export class AuditLogRepository extends BaseJsonRepository {
    constructor(dataDir, jsonStore) {
        super(path.join(dataDir, "audit-logs.json"), jsonStore);
    }

    findAllNewestFirst() {
        return this.findAll().reverse();
    }
}

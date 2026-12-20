import fs from "node:fs";
import path from "node:path";

/**
 * Safe JSON file helper: initializes missing files as [], preserves malformed files by throwing
 * an explicit startup error, and uses temp-file + rename so partial writes never corrupt data.
 */
export class JsonStore {
    readList(filePath) {
        const dir = path.dirname(filePath);
        fs.mkdirSync(dir, { recursive: true });

        if (!fs.existsSync(filePath)) {
            this.writeList(filePath, []);
            return [];
        }

        const raw = fs.readFileSync(filePath, "utf8");
        if (!raw.trim()) {
            throw new Error(`JSON data file is empty and cannot be parsed safely: ${filePath}`);
        }

        try {
            const parsed = JSON.parse(raw);
            if (!Array.isArray(parsed)) {
                throw new Error("Root JSON value must be an array.");
            }
            return parsed;
        } catch (err) {
            throw new Error(`Failed to load JSON data from ${filePath}: ${err.message}`);
        }
    }

    writeList(filePath, items) {
        const dir = path.dirname(filePath);
        fs.mkdirSync(dir, { recursive: true });

        const tempPath = `${filePath}.${process.pid}.${Date.now()}.tmp`;
        fs.writeFileSync(tempPath, JSON.stringify(items, null, 2), "utf8");
        fs.renameSync(tempPath, filePath);
    }
}

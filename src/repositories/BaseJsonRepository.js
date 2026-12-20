/**
 * Base repository providing O(1) Map lookup and automatic JSON-file persistence.
 */
export class BaseJsonRepository {
    constructor(filePath, jsonStore, hydrate = (raw) => raw, getKey = (item) => item.id) {
        this.filePath = filePath;
        this.jsonStore = jsonStore;
        this.hydrate = hydrate;
        this.getKey = getKey;
        this.itemsById = new Map();
        this.reload();
    }

    reload() {
        const rawList = this.jsonStore.readList(this.filePath);
        this.itemsById.clear();
        for (const raw of rawList) {
            const entity = this.hydrate(raw);
            const key = this.getKey(entity);
            if (key) {
                this.itemsById.set(key, entity);
            }
        }
    }

    findAll() {
        return Array.from(this.itemsById.values());
    }

    findById(id) {
        if (!id || !String(id).trim()) return null;
        return this.itemsById.get(String(id).trim()) || null;
    }

    save(entity) {
        this.itemsById.set(this.getKey(entity), entity);
        this.persist();
        return entity;
    }

    deleteById(id) {
        if (!id || !String(id).trim()) return false;
        const removed = this.itemsById.delete(String(id).trim());
        if (removed) {
            this.persist();
        }
        return removed;
    }

    persist() {
        const serialized = this.findAll().map((item) =>
            typeof item.toJSON === "function" ? item.toJSON() : item
        );
        this.jsonStore.writeList(this.filePath, serialized);
    }
}

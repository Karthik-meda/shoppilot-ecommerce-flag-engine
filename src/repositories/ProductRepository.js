import path from "node:path";
import { Product } from "../models/Product.js";
import { BaseJsonRepository } from "./BaseJsonRepository.js";

export class ProductRepository extends BaseJsonRepository {
    constructor(dataDir, jsonStore) {
        super(path.join(dataDir, "products.json"), jsonStore, (raw) => new Product(raw));
    }

    findAvailable() {
        return this.findAll().filter((product) => product.available);
    }
}

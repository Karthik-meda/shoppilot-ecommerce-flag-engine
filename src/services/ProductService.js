import crypto from "node:crypto";
import { Product } from "../models/Product.js";
import { NotFoundError, ValidationError } from "../utils/errors.js";

export class ProductService {
    constructor(productRepository, orderRepository = null) {
        this.productRepository = productRepository;
        this.orderRepository = orderRepository;
    }

    listAvailableProducts() {
        return this.productRepository.findAvailable();
    }

    listAllProducts() {
        return this.productRepository.findAll();
    }

    getProductById(id) {
        const product = this.productRepository.findById(id);
        if (!product) {
            throw new NotFoundError(`Product not found: ${id}`);
        }
        return product;
    }

    searchAvailableProducts({ query, category, minPrice, maxPrice, sort } = {}) {
        if (minPrice !== undefined && minPrice !== null && minPrice < 0) {
            throw new ValidationError("Minimum price filter cannot be negative.");
        }
        if (maxPrice !== undefined && maxPrice !== null && maxPrice < 0) {
            throw new ValidationError("Maximum price filter cannot be negative.");
        }
        if (minPrice != null && maxPrice != null && minPrice > maxPrice) {
            throw new ValidationError("Minimum price cannot exceed maximum price.");
        }

        const q = query ? String(query).trim().toLowerCase() : "";
        const cat = category ? String(category).trim().toLowerCase() : "";

        const filtered = this.productRepository.findAvailable().filter((product) => {
            if (q) {
                const matches =
                    product.name.toLowerCase().includes(q) ||
                    product.description.toLowerCase().includes(q) ||
                    product.category.toLowerCase().includes(q);
                if (!matches) return false;
            }
            if (cat && product.category.toLowerCase() !== cat) return false;
            if (minPrice != null && product.price < minPrice) return false;
            if (maxPrice != null && product.price > maxPrice) return false;
            return true;
        });

        if (sort === "price_asc") {
            return [...filtered].sort((a, b) => a.price - b.price);
        }
        if (sort === "price_desc") {
            return [...filtered].sort((a, b) => b.price - a.price);
        }
        return filtered;
    }

    createProduct(payload) {
        if (!payload) throw new ValidationError("Product payload is required.");

        const now = new Date().toISOString();
        const product = new Product({
            id: `prod-${crypto.randomUUID().slice(0, 8)}`,
            name: payload.name,
            description: payload.description || "",
            category: payload.category,
            price: payload.price,
            imageUrl: payload.imageUrl || null,
            available: payload.available === undefined || payload.available === null ? true : Boolean(payload.available),
            createdAt: now,
            updatedAt: now
        });

        return this.productRepository.save(product);
    }

    updateProduct(id, payload) {
        if (!payload) throw new ValidationError("Product payload is required.");

        const existing = this.getProductById(id);
        const available = payload.available === undefined || payload.available === null
            ? existing.available
            : Boolean(payload.available);

        existing.updateDetails({
            name: payload.name,
            description: payload.description,
            category: payload.category,
            price: payload.price,
            imageUrl: payload.imageUrl,
            available
        });

        return this.productRepository.save(existing);
    }

    deleteOrDeactivateProduct(id, deactivateOnly = false) {
        const existing = this.getProductById(id);
        const referencedInOrders = this.orderRepository
            ? this.orderRepository.existsOrderWithProduct(existing.id)
            : false;

        if (deactivateOnly || referencedInOrders) {
            existing.updateDetails({
                name: existing.name,
                description: existing.description,
                category: existing.category,
                price: existing.price,
                imageUrl: existing.imageUrl,
                available: false
            });
            this.productRepository.save(existing);
            return { id: existing.id, action: "deactivated", product: existing };
        }

        this.productRepository.deleteById(existing.id);
        return { id: existing.id, action: "deleted", product: null };
    }
}

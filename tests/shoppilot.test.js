import assert from "node:assert/strict";
import fs from "node:fs";
import os from "node:os";
import path from "node:path";
import { afterEach, beforeEach, describe, it } from "node:test";

import { LogicalOperator, OrderStatus, RuleOperator, RuleType, UserRole } from "../src/enums/constants.js";
import { FeatureFlag } from "../src/models/FeatureFlag.js";
import { AuditLogRepository } from "../src/repositories/AuditLogRepository.js";
import { CartRepository } from "../src/repositories/CartRepository.js";
import { FeatureFlagRepository } from "../src/repositories/FeatureFlagRepository.js";
import { OrderRepository } from "../src/repositories/OrderRepository.js";
import { ProductRepository } from "../src/repositories/ProductRepository.js";
import { SessionRepository } from "../src/repositories/SessionRepository.js";
import { UserRepository } from "../src/repositories/UserRepository.js";
import { FeatureEvaluator } from "../src/rules/FeatureEvaluator.js";
import { AuthService } from "../src/services/AuthService.js";
import { CartService, STANDARD_DELIVERY_FEE } from "../src/services/CartService.js";
import { FeatureFlagService } from "../src/services/FeatureFlagService.js";
import { DEMO_PAYMENT_METHOD, OrderService } from "../src/services/OrderService.js";
import { ProductService } from "../src/services/ProductService.js";
import { ConflictError, ForbiddenError, NotFoundError, UnauthorizedError, ValidationError } from "../src/utils/errors.js";
import { JsonStore } from "../src/utils/jsonStore.js";

describe("ShopPilot Node.js + Express OOP Suite", () => {
    let tempDir;
    let store;

    beforeEach(() => {
        tempDir = fs.mkdtempSync(path.join(os.tmpdir(), "shoppilot-node-test-"));
        store = new JsonStore();
    });

    afterEach(() => {
        fs.rmSync(tempDir, { recursive: true, force: true });
    });

    it("ProductRepository initializes empty file, persists across restarts, and protects malformed JSON", () => {
        const repo1 = new ProductRepository(tempDir, store);
        const productsFile = path.join(tempDir, "products.json");
        assert.equal(fs.existsSync(productsFile), true);
        assert.deepEqual(repo1.findAll(), []);

        const service1 = new ProductService(repo1);
        const created = service1.createProduct({
            name: "Wireless Mouse",
            description: "Ergonomic 2.4GHz mouse",
            category: "Electronics",
            price: 799
        });

        const repo2 = new ProductRepository(tempDir, store);
        assert.equal(repo2.findAll().length, 1);
        assert.equal(repo2.findById(created.id).name, "Wireless Mouse");

        fs.writeFileSync(productsFile, "{ broken json", "utf8");
        assert.throws(() => new ProductRepository(tempDir, store), /Failed to load JSON data/);
        assert.equal(fs.readFileSync(productsFile, "utf8"), "{ broken json");
    });

    it("ProductService validates inputs, filters, searches case-insensitively, and sorts", () => {
        const service = new ProductService(new ProductRepository(tempDir, store));

        assert.throws(() => service.createProduct({ name: " ", category: "Tech", price: 100 }), ValidationError);
        assert.throws(() => service.createProduct({ name: "Mouse", category: "Tech", price: -10 }), ValidationError);

        service.createProduct({ name: "Wireless Mouse", description: "Optical", category: "Electronics", price: 799 });
        service.createProduct({ name: "Mechanical Keyboard", description: "Wireless tactile", category: "Electronics", price: 2499 });
        service.createProduct({ name: "Hidden Charger", description: "Off", category: "Electronics", price: 500, available: false });

        const results = service.searchAvailableProducts({ query: "WIRELESS", sort: "price_desc" });
        assert.equal(results.length, 2);
        assert.equal(results[0].name, "Mechanical Keyboard");
        assert.equal(results[1].name, "Wireless Mouse");
    });

    it("AuthService hashes passwords with built-in scrypt, enforces sessions/expiry, and seeds admin", () => {
        const userRepo = new UserRepository(tempDir, store);
        const sessionRepo = new SessionRepository(tempDir, store);
        let currentTime = new Date("2026-12-20T05:00:00Z");

        const auth = new AuthService(userRepo, sessionRepo, 30 * 60 * 1000, () => currentTime);
        auth.ensureDefaultAdmin("admin@shoppilot.local", "Admin@123");

        const customer = auth.registerCustomer({
            displayName: "Aarav",
            emailOrUserId: "aarav@test.com",
            password: "password123",
            city: "Hyderabad"
        });
        assert.equal(customer.role, UserRole.CUSTOMER);

        const storedUser = userRepo.findByEmailOrUserId("AARAV@test.com");
        assert.notEqual(storedUser.passwordHash, "password123");
        assert.equal(storedUser.passwordHash.includes(":"), true);

        assert.throws(
            () => auth.registerCustomer({ displayName: "Dup", emailOrUserId: "aarav@test.com", password: "password123" }),
            ConflictError
        );
        assert.throws(
            () => auth.login({ emailOrUserId: "admin@shoppilot.local", password: "wrong" }),
            UnauthorizedError
        );

        const login = auth.login({ emailOrUserId: "aarav@test.com", password: "password123" });
        assert.equal(auth.authenticateSession(login.session.sessionId).displayName, "Aarav");

        currentTime = new Date("2026-12-20T05:31:00Z");
        assert.equal(auth.authenticateSession(login.session.sessionId), null);
    });

    it("FeatureEvaluator handles kill switch, membership/min-order, location, deterministic rollout, and groups", () => {
        const flagRepo = new FeatureFlagRepository(tempDir, store);
        const auditRepo = new AuditLogRepository(tempDir, store);
        const evaluator = new FeatureEvaluator();
        const flagService = new FeatureFlagService(flagRepo, evaluator, auditRepo);
        flagService.ensureDefaultFlags();

        // Global kill switch off always returns false
        const disabledFlag = new FeatureFlag({
            id: "f-off",
            key: "TEST_OFF",
            name: "Off",
            enabled: false,
            ruleConfig: {
                operator: LogicalOperator.AND,
                conditions: [{ type: RuleType.MIN_ORDER_AMOUNT, operator: RuleOperator.GTE, value: "1" }]
            }
        });
        assert.equal(evaluator.evaluate(disabledFlag, { orderAmount: 5000 }).enabled, false);

        // FREE_DELIVERY: member OR >= 999
        assert.equal(flagService.evaluateForUser("FREE_DELIVERY", { id: "c1", role: UserRole.CUSTOMER }, 500).enabled, false);
        assert.equal(flagService.evaluateForUser("FREE_DELIVERY", { id: "c1", role: UserRole.CUSTOMER }, 999).enabled, true);
        assert.equal(flagService.evaluateForUser("FREE_DELIVERY", { id: "c2", role: UserRole.CUSTOMER, membershipType: "PRIME" }, 100).enabled, true);

        // EXPRESS_DELIVERY: Hyderabad or Bengaluru
        assert.equal(flagService.evaluateForUser("EXPRESS_DELIVERY", { id: "c1", role: UserRole.CUSTOMER, city: "hyderabad" }, 0).enabled, true);
        assert.equal(flagService.evaluateForUser("EXPRESS_DELIVERY", { id: "c1", role: UserRole.CUSTOMER, city: "Pune" }, 0).enabled, false);

        // NEW_CHECKOUT_UI: deterministic cohort + safe false for anonymous
        const r1 = flagService.evaluateForUser("NEW_CHECKOUT_UI", { id: "cust-stable-42", role: UserRole.CUSTOMER }, 0).enabled;
        const r2 = flagService.evaluateForUser("NEW_CHECKOUT_UI", { id: "cust-stable-42", role: UserRole.CUSTOMER }, 0).enabled;
        assert.equal(r1, r2);
        assert.equal(flagService.evaluateForUser("NEW_CHECKOUT_UI", null, 0).enabled, false);

        // Nested group: (PRIME AND >= 500) OR Hyderabad
        const grouped = new FeatureFlag({
            id: "f-grp",
            key: "GROUPED_FLAG",
            name: "Grouped",
            enabled: true,
            ruleConfig: {
                operator: LogicalOperator.OR,
                conditions: [{ type: RuleType.LOCATION, operator: RuleOperator.EQUALS, value: "Hyderabad" }],
                groups: [{
                    operator: LogicalOperator.AND,
                    conditions: [
                        { type: RuleType.MEMBERSHIP, operator: RuleOperator.EQUALS, value: "PRIME" },
                        { type: RuleType.MIN_ORDER_AMOUNT, operator: RuleOperator.GTE, value: "500" }
                    ]
                }]
            }
        });
        assert.equal(evaluator.evaluate(grouped, { membershipType: "PRIME", orderAmount: 600, city: "Mumbai" }).enabled, true);
        assert.equal(evaluator.evaluate(grouped, { membershipType: "PRIME", orderAmount: 200, city: "Mumbai" }).enabled, false);
    });

    it("CartService & OrderService integrate FREE_DELIVERY, preserve snapshots, and enforce ownership", () => {
        const productRepo = new ProductRepository(tempDir, store);
        const cartRepo = new CartRepository(tempDir, store);
        const orderRepo = new OrderRepository(tempDir, store);
        const flagRepo = new FeatureFlagRepository(tempDir, store);
        const auditRepo = new AuditLogRepository(tempDir, store);

        const flagService = new FeatureFlagService(flagRepo, new FeatureEvaluator(), auditRepo);
        flagService.ensureDefaultFlags();

        const productService = new ProductService(productRepo, orderRepo);
        const cartService = new CartService(cartRepo, productRepo, flagService);
        const orderService = new OrderService(orderRepo, cartRepo, productRepo, cartService, flagService);

        const c1 = { id: "cust-1", role: UserRole.CUSTOMER, city: "Hyderabad", membershipType: null };
        const c2 = { id: "cust-2", role: UserRole.CUSTOMER, city: "Pune", membershipType: null };
        const admin = { id: "admin-1", role: UserRole.ADMIN };

        const cable = productService.createProduct({ name: "USB-C Cable", category: "Accessories", price: 400 });
        const keyboard = productService.createProduct({ name: "Keyboard", category: "Electronics", price: 1200 });
        const hidden = productService.createProduct({ name: "Hidden", category: "Tech", price: 300, available: false });

        assert.throws(() => cartService.addItem(c1, { productId: hidden.id, quantity: 1 }), ValidationError);

        const smallCart = cartService.addItem(c1, { productId: cable.id, quantity: 1 });
        assert.equal(smallCart.deliveryFee, STANDARD_DELIVERY_FEE);
        assert.equal(smallCart.expressDeliveryEligible, true);

        const bigCart = cartService.addItem(c1, { productId: keyboard.id, quantity: 1 });
        assert.equal(bigCart.freeDeliveryApplied, true);
        assert.equal(bigCart.deliveryFee, 0);

        const order = orderService.placeDemoOrder(c1);
        assert.equal(order.status, OrderStatus.PLACED);
        assert.equal(order.paymentMethod, DEMO_PAYMENT_METHOD);
        assert.equal(order.total, 1600);
        assert.equal(cartService.getCart(c1).items.length, 0);

        assert.throws(() => orderService.getOrderById(order.id, c2), ForbiddenError);
        assert.equal(orderService.getOrderById(order.id, admin).id, order.id);

        // Editing price or deleting referenced product keeps historical snapshot and deactivates product.
        productService.updateProduct(keyboard.id, { name: "Keyboard v2", category: "Electronics", price: 1999, available: true });
        const delResult = productService.deleteOrDeactivateProduct(keyboard.id, false);
        assert.equal(delResult.action, "deactivated");
        assert.equal(orderService.getOrderById(order.id, c1).items[1].productName, "Keyboard");
        assert.throws(() => productService.getProductById("missing-id"), NotFoundError);
    });
});

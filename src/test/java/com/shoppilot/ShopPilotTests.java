package com.shoppilot;

import com.shoppilot.enums.LogicalOperator;
import com.shoppilot.enums.OrderStatus;
import com.shoppilot.enums.RuleOperator;
import com.shoppilot.enums.RuleType;
import com.shoppilot.enums.UserRole;
import com.shoppilot.model.EvaluationContext;
import com.shoppilot.model.FeatureFlag;
import com.shoppilot.model.Order;
import com.shoppilot.model.Product;
import com.shoppilot.model.RuleConfig;
import com.shoppilot.model.RuleConfig.RuleCondition;
import com.shoppilot.model.RuleConfig.RuleGroup;
import com.shoppilot.model.User;
import com.shoppilot.repository.JsonAuditLogRepository;
import com.shoppilot.repository.JsonCartRepository;
import com.shoppilot.repository.JsonFeatureFlagRepository;
import com.shoppilot.repository.JsonOrderRepository;
import com.shoppilot.repository.JsonProductRepository;
import com.shoppilot.repository.JsonSessionRepository;
import com.shoppilot.repository.JsonUserRepository;
import com.shoppilot.rules.FeatureEvaluator;
import com.shoppilot.service.AuthService;
import com.shoppilot.service.AuthService.LoginResult;
import com.shoppilot.service.AuthService.UserProfile;
import com.shoppilot.service.CartService;
import com.shoppilot.service.ConflictException;
import com.shoppilot.service.FeatureFlagService;
import com.shoppilot.service.ForbiddenException;
import com.shoppilot.service.OrderService;
import com.shoppilot.service.ProductService;
import com.shoppilot.service.UnauthorizedException;
import com.shoppilot.service.ValidationException;
import com.shoppilot.util.JsonFileStore;
import com.shoppilot.util.JsonUtil;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Dependency-free Pure Java 21 unit test suite for ShopPilot.
 */
public class ShopPilotTests {

    private static int passed = 0;

    public static void main(String[] args) throws IOException {
        testJsonUtilRoundTripAndErrors();
        testRepositoryPersistenceAndMalformedProtection();
        testProductValidationSearchAndSort();
        testAuthPbkdf2SessionsAndExpiry();
        testFeatureEvaluatorRulesAndGroups();
        testCartOrderPricingSnapshotsAndOwnership();

        System.out.println("ALL " + passed + " PURE JAVA TESTS PASSED");
    }

    private static void testJsonUtilRoundTripAndErrors() {
        String json = "{\"name\":\"Desk \\\"Pro\\\"\",\"price\":999.5,\"tags\":[\"a\",\"b\"],\"ok\":true,\"note\":null}";
        Map<String, Object> parsed = JsonUtil.parseObject(json);
        assertEquals("Desk \"Pro\"", parsed.get("name"));
        assertEquals(new BigDecimal("999.5"), parsed.get("price"));
        assertEquals(Boolean.TRUE, parsed.get("ok"));
        assertEquals(null, parsed.get("note"));

        String roundTrip = JsonUtil.stringify(parsed);
        assertEquals("Desk \"Pro\"", JsonUtil.parseObject(roundTrip).get("name"));
        assertThrows(IllegalArgumentException.class, () -> JsonUtil.parse("{ broken json"));
        passed++;
    }

    private static void testRepositoryPersistenceAndMalformedProtection() throws IOException {
        Path dir = Files.createTempDirectory("sp-java-repo-");
        try {
            JsonFileStore store = new JsonFileStore();
            JsonProductRepository repo1 = new JsonProductRepository(dir, store);
            Path productsFile = dir.resolve("products.json");
            assertTrue(Files.exists(productsFile));
            assertEquals(0, repo1.findAll().size());

            ProductService service = new ProductService(repo1);
            Product p = service.createProduct("Wireless Mouse", "Optical \"2.4G\"", "Electronics", new BigDecimal("799"), null, true);

            JsonProductRepository repo2 = new JsonProductRepository(dir, store);
            assertEquals(1, repo2.findAll().size());
            assertEquals("Optical \"2.4G\"", repo2.findById(p.getId()).orElseThrow().getDescription());

            Files.writeString(productsFile, "{ corrupted");
            assertThrows(IllegalStateException.class, () -> new JsonProductRepository(dir, store));
            assertEquals("{ corrupted", Files.readString(productsFile));
            passed++;
        } finally {
            deleteDir(dir);
        }
    }

    private static void testProductValidationSearchAndSort() throws IOException {
        Path dir = Files.createTempDirectory("sp-java-prod-");
        try {
            ProductService service = new ProductService(new JsonProductRepository(dir, new JsonFileStore()));
            assertThrows(ValidationException.class, () -> service.createProduct(" ", "d", "Tech", BigDecimal.TEN, null, true));
            assertThrows(ValidationException.class, () -> service.createProduct("Mouse", "d", "Tech", new BigDecimal("-5"), null, true));

            service.createProduct("Wireless Mouse", "Ergonomic", "Electronics", new BigDecimal("799"), null, true);
            service.createProduct("Mechanical Keyboard", "Wireless tactile", "Electronics", new BigDecimal("2499"), null, true);
            service.createProduct("Hidden Item", "Off", "Electronics", new BigDecimal("500"), null, false);

            List<Product> results = service.searchAvailableProducts("WIRELESS", null, null, null, "price_desc");
            assertEquals(2, results.size());
            assertEquals("Mechanical Keyboard", results.get(0).getName());
            assertEquals("Wireless Mouse", results.get(1).getName());
            passed++;
        } finally {
            deleteDir(dir);
        }
    }

    private static void testAuthPbkdf2SessionsAndExpiry() throws IOException {
        Path dir = Files.createTempDirectory("sp-java-auth-");
        try {
            JsonFileStore store = new JsonFileStore();
            JsonUserRepository userRepo = new JsonUserRepository(dir, store);
            JsonSessionRepository sessionRepo = new JsonSessionRepository(dir, store);
            Instant start = Instant.parse("2026-12-20T05:00:00Z");

            AuthService auth = new AuthService(userRepo, sessionRepo, Duration.ofMinutes(30), Clock.fixed(start, ZoneOffset.UTC));
            auth.ensureDefaultAdmin("admin@shoppilot.local", "Admin@123");

            UserProfile c1 = auth.registerCustomer("Aarav", "aarav@test.com", "password123", "Hyderabad");
            assertEquals(UserRole.CUSTOMER, c1.role());

            User persisted = userRepo.findByEmailOrUserId("AARAV@test.com").orElseThrow();
            assertTrue(persisted.getPasswordHash().startsWith("pbkdf2$"));
            assertTrue(!persisted.getPasswordHash().contains("password123"));

            assertThrows(ConflictException.class, () -> auth.registerCustomer("Dup", "aarav@test.com", "password123", null));
            assertThrows(UnauthorizedException.class, () -> auth.login("admin@shoppilot.local", "wrong"));

            LoginResult login = auth.login("aarav@test.com", "password123");
            assertTrue(auth.authenticateSession(login.session().getSessionId()).isPresent());

            AuthService expiredAuth = new AuthService(
                    userRepo, sessionRepo, Duration.ofMinutes(30), Clock.fixed(start.plus(Duration.ofMinutes(31)), ZoneOffset.UTC)
            );
            assertTrue(expiredAuth.authenticateSession(login.session().getSessionId()).isEmpty());
            passed++;
        } finally {
            deleteDir(dir);
        }
    }

    private static void testFeatureEvaluatorRulesAndGroups() throws IOException {
        Path dir = Files.createTempDirectory("sp-java-flag-");
        try {
            JsonFileStore store = new JsonFileStore();
            JsonFeatureFlagRepository flagRepo = new JsonFeatureFlagRepository(dir, store);
            JsonAuditLogRepository auditRepo = new JsonAuditLogRepository(dir, store);
            FeatureEvaluator evaluator = new FeatureEvaluator();
            FeatureFlagService service = new FeatureFlagService(flagRepo, evaluator, auditRepo);
            service.ensureDefaultFlags();

            FeatureFlag offFlag = new FeatureFlag(
                    "f-off", "OFF_FLAG", "Off", "", false,
                    new RuleConfig(LogicalOperator.AND, List.of(new RuleCondition(RuleType.MIN_ORDER_AMOUNT, RuleOperator.GTE, "1")), List.of()),
                    null, "system"
            );
            assertTrue(!evaluator.evaluate(offFlag, new EvaluationContext("c1", "PRIME", new BigDecimal("5000"), "Hyderabad")).enabled());

            assertTrue(!service.evaluateForUser("FREE_DELIVERY", new UserProfile("c1", "A", "a@t.com", UserRole.CUSTOMER, null, "Delhi", null, true), new BigDecimal("500")).enabled());
            assertTrue(service.evaluateForUser("FREE_DELIVERY", new UserProfile("c1", "A", "a@t.com", UserRole.CUSTOMER, null, "Delhi", null, true), new BigDecimal("999")).enabled());
            assertTrue(service.evaluateForUser("EXPRESS_DELIVERY", new UserProfile("c1", "A", "a@t.com", UserRole.CUSTOMER, null, "Bengaluru", null, true), BigDecimal.ZERO).enabled());

            boolean r1 = service.evaluateForUser("NEW_CHECKOUT_UI", new UserProfile("cust-stable-42", "A", "a", UserRole.CUSTOMER, null, null, null, true), BigDecimal.ZERO).enabled();
            boolean r2 = service.evaluateForUser("NEW_CHECKOUT_UI", new UserProfile("cust-stable-42", "A", "a", UserRole.CUSTOMER, null, null, null, true), BigDecimal.ZERO).enabled();
            assertEquals(r1, r2);
            assertTrue(!service.evaluateForUser("NEW_CHECKOUT_UI", null, BigDecimal.ZERO).enabled());

            FeatureFlag grouped = new FeatureFlag(
                    "f-grp", "VIP_EXPRESS", "VIP", "", true,
                    new RuleConfig(
                            LogicalOperator.OR,
                            List.of(new RuleCondition(RuleType.LOCATION, RuleOperator.EQUALS, "Hyderabad")),
                            List.of(new RuleGroup(LogicalOperator.AND, List.of(
                                    new RuleCondition(RuleType.MEMBERSHIP, RuleOperator.EQUALS, "PRIME"),
                                    new RuleCondition(RuleType.MIN_ORDER_AMOUNT, RuleOperator.GTE, "500")
                            )))
                    ),
                    null, "admin"
            );
            assertTrue(evaluator.evaluate(grouped, new EvaluationContext("c1", "PRIME", new BigDecimal("600"), "Mumbai")).enabled());
            assertTrue(!evaluator.evaluate(grouped, new EvaluationContext("c1", "PRIME", new BigDecimal("200"), "Mumbai")).enabled());
            passed++;
        } finally {
            deleteDir(dir);
        }
    }

    private static void testCartOrderPricingSnapshotsAndOwnership() throws IOException {
        Path dir = Files.createTempDirectory("sp-java-shop-");
        try {
            JsonFileStore store = new JsonFileStore();
            JsonProductRepository productRepo = new JsonProductRepository(dir, store);
            JsonCartRepository cartRepo = new JsonCartRepository(dir, store);
            JsonOrderRepository orderRepo = new JsonOrderRepository(dir, store);
            JsonFeatureFlagRepository flagRepo = new JsonFeatureFlagRepository(dir, store);
            JsonAuditLogRepository auditRepo = new JsonAuditLogRepository(dir, store);

            FeatureFlagService flagService = new FeatureFlagService(flagRepo, new FeatureEvaluator(), auditRepo);
            flagService.ensureDefaultFlags();

            ProductService productService = new ProductService(productRepo, orderRepo);
            CartService cartService = new CartService(cartRepo, productRepo, flagService);
            OrderService orderService = new OrderService(orderRepo, cartRepo, productRepo, cartService, flagService);

            UserProfile c1 = new UserProfile("cust-1", "Riya", "riya@test.com", UserRole.CUSTOMER, null, "Hyderabad", null, true);
            UserProfile c2 = new UserProfile("cust-2", "Vikram", "vikram@test.com", UserRole.CUSTOMER, null, "Pune", null, true);
            UserProfile admin = new UserProfile("admin-1", "Admin", "admin@shoppilot.local", UserRole.ADMIN, null, null, null, true);

            Product cable = productService.createProduct("USB-C Cable", "Braided", "Accessories", new BigDecimal("400"), null, true);
            Product keyboard = productService.createProduct("Keyboard", "Mechanical", "Electronics", new BigDecimal("1200"), null, true);
            Product hidden = productService.createProduct("Hidden", "Out", "Tech", new BigDecimal("300"), null, false);

            assertThrows(ValidationException.class, () -> cartService.addItem(c1, hidden.getId(), 1));

            var smallCart = cartService.addItem(c1, cable.getId(), 1);
            assertEquals(CartService.STANDARD_DELIVERY_FEE, smallCart.deliveryFee());
            assertTrue(smallCart.expressDeliveryEligible());

            var bigCart = cartService.addItem(c1, keyboard.getId(), 1);
            assertTrue(bigCart.freeDeliveryApplied());
            assertEquals(new BigDecimal("0.00"), bigCart.deliveryFee());

            Order order = orderService.placeDemoOrder(c1, null);
            assertEquals(OrderStatus.PLACED, order.getStatus());
            assertEquals(new BigDecimal("1600.00"), order.getTotal());
            assertEquals(0, cartService.getCart(c1).items().size());

            assertThrows(ForbiddenException.class, () -> orderService.getOrderById(order.getId(), c2));
            assertEquals(order.getId(), orderService.getOrderById(order.getId(), admin).getId());

            productService.updateProduct(keyboard.getId(), "Keyboard v2", "Updated", "Electronics", new BigDecimal("1999"), null, true);
            var del = productService.deleteOrDeactivateProduct(keyboard.getId(), false);
            assertEquals("deactivated", del.action());
            assertEquals("Keyboard", orderService.getOrderById(order.getId(), c1).getItems().get(1).getProductName());
            passed++;
        } finally {
            deleteDir(dir);
        }
    }

    private static void assertTrue(boolean cond) {
        if (!cond) throw new AssertionError("Expected true but was false.");
    }

    private static void assertEquals(Object expected, Object actual) {
        if (!Objects.equals(expected, actual)) {
            throw new AssertionError("Expected <" + expected + "> but got <" + actual + ">.");
        }
    }

    private static void assertThrows(Class<? extends Throwable> type, Runnable fn) {
        try {
            fn.run();
        } catch (Throwable t) {
            if (type.isInstance(t)) return;
            throw new AssertionError("Expected " + type.getSimpleName() + " but threw " + t.getClass().getSimpleName(), t);
        }
        throw new AssertionError("Expected " + type.getSimpleName() + " to be thrown.");
    }

    private static void deleteDir(Path dir) throws IOException {
        try (var walk = Files.walk(dir)) {
            walk.sorted(Comparator.reverseOrder()).forEach(p -> {
                try { Files.deleteIfExists(p); } catch (IOException ignored) {}
            });
        }
    }
}

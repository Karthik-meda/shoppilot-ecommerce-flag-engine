package com.shoppilot.rules;

import com.shoppilot.config.AppConfig;
import com.shoppilot.enums.LogicalOperator;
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
import com.shoppilot.repository.JsonCartRepository;
import com.shoppilot.repository.JsonFeatureFlagRepository;
import com.shoppilot.repository.JsonOrderRepository;
import com.shoppilot.repository.JsonProductRepository;
import com.shoppilot.rules.FeatureEvaluator.EvaluationResult;
import com.shoppilot.service.AuthService.UserProfile;
import com.shoppilot.service.CartService;
import com.shoppilot.service.CartService.AddCartItemRequest;
import com.shoppilot.service.FeatureFlagService;
import com.shoppilot.service.OrderService;
import com.shoppilot.service.ProductService;
import com.shoppilot.service.ProductService.ProductRequest;
import com.shoppilot.util.JsonFileStore;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FeatureEvaluatorTest {

    @TempDir
    Path tempDir;

    private final FeatureEvaluator evaluator = new FeatureEvaluator();

    @Test
    void globalKillSwitchOff_alwaysEvaluatesFalse() {
        FeatureFlag disabledFlag = new FeatureFlag(
                "f-1",
                "FREE_DELIVERY",
                "Free Delivery",
                "Test",
                false,
                new RuleConfig(
                        LogicalOperator.OR,
                        List.of(new RuleCondition(RuleType.MIN_ORDER_AMOUNT, RuleOperator.GTE, "100")),
                        List.of()
                ),
                null,
                "admin"
        );

        EvaluationContext matchingContext = new EvaluationContext(
                "cust-1", "PRIME", new BigDecimal("5000"), "Hyderabad"
        );
        EvaluationResult result = evaluator.evaluate(disabledFlag, matchingContext);

        assertFalse(result.enabled());
        assertFalse(result.globallyEnabled());
    }

    @Test
    void freeDelivery_matchesMemberOrMinOrderThreshold() {
        JsonFileStore store = new JsonFileStore(AppConfig.createObjectMapper());
        JsonFeatureFlagRepository repo = new JsonFeatureFlagRepository(tempDir, store);
        FeatureFlagService service = new FeatureFlagService(repo, evaluator);
        service.ensureDefaultFlags();

        FeatureFlag freeDelivery = repo.findByKey("FREE_DELIVERY").orElseThrow();

        // Non-member with small order -> false
        assertFalse(evaluator.evaluate(freeDelivery,
                new EvaluationContext("cust-1", null, new BigDecimal("500"), "Delhi")).enabled());

        // Non-member with order >= 999 -> true
        assertTrue(evaluator.evaluate(freeDelivery,
                new EvaluationContext("cust-1", null, new BigDecimal("999.00"), "Delhi")).enabled());

        // Eligible member with small order -> true
        assertTrue(evaluator.evaluate(freeDelivery,
                new EvaluationContext("cust-2", "PRIME", new BigDecimal("199.00"), "Delhi")).enabled());
    }

    @Test
    void expressDelivery_matchesTargetCitiesCaseInsensitively() {
        JsonFileStore store = new JsonFileStore(AppConfig.createObjectMapper());
        JsonFeatureFlagRepository repo = new JsonFeatureFlagRepository(tempDir, store);
        new FeatureFlagService(repo, evaluator).ensureDefaultFlags();

        FeatureFlag express = repo.findByKey("EXPRESS_DELIVERY").orElseThrow();

        assertTrue(evaluator.evaluate(express,
                new EvaluationContext("cust-1", null, BigDecimal.ZERO, "hyderabad")).enabled());
        assertTrue(evaluator.evaluate(express,
                new EvaluationContext("cust-2", null, BigDecimal.ZERO, " Bengaluru ")).enabled());
        assertFalse(evaluator.evaluate(express,
                new EvaluationContext("cust-3", null, BigDecimal.ZERO, "Pune")).enabled());
        assertFalse(evaluator.evaluate(express, EvaluationContext.anonymous()).enabled());
    }

    @Test
    void percentageRollout_isDeterministicPerCustomerAndFlagKey() {
        FeatureFlag flag30 = new FeatureFlag(
                "f-rollout",
                "NEW_CHECKOUT_UI",
                "New Checkout UI",
                "30% cohort",
                true,
                new RuleConfig(
                        LogicalOperator.AND,
                        List.of(new RuleCondition(RuleType.PERCENTAGE, RuleOperator.ROLLOUT, "30")),
                        List.of()
                ),
                null,
                "system"
        );

        EvaluationContext cust = new EvaluationContext("cust-stable-42", null, BigDecimal.ZERO, null);
        boolean first = evaluator.evaluate(flag30, cust).enabled();
        boolean second = evaluator.evaluate(flag30, cust).enabled();
        assertEquals(first, second);

        // Anonymous context safely returns false.
        assertFalse(evaluator.evaluate(flag30, EvaluationContext.anonymous()).enabled());

        // 0% and 100% bounds
        flag30.setRuleConfig(new RuleConfig(
                LogicalOperator.AND,
                List.of(new RuleCondition(RuleType.PERCENTAGE, RuleOperator.ROLLOUT, "0")),
                List.of()
        ));
        assertFalse(evaluator.evaluate(flag30, cust).enabled());

        flag30.setRuleConfig(new RuleConfig(
                LogicalOperator.AND,
                List.of(new RuleCondition(RuleType.PERCENTAGE, RuleOperator.ROLLOUT, "100")),
                List.of()
        ));
        assertTrue(evaluator.evaluate(flag30, cust).enabled());
    }

    @Test
    void ruleGroups_combineAndOrPredictably() {
        // (MEMBERSHIP == PRIME AND ORDER >= 500) OR (LOCATION == Hyderabad)
        FeatureFlag grouped = new FeatureFlag(
                "f-group",
                "VIP_EXPRESS",
                "VIP Express",
                "Grouped rule test",
                true,
                new RuleConfig(
                        LogicalOperator.OR,
                        List.of(new RuleCondition(RuleType.LOCATION, RuleOperator.EQUALS, "Hyderabad")),
                        List.of(new RuleGroup(
                                LogicalOperator.AND,
                                List.of(
                                        new RuleCondition(RuleType.MEMBERSHIP, RuleOperator.EQUALS, "PRIME"),
                                        new RuleCondition(RuleType.MIN_ORDER_AMOUNT, RuleOperator.GTE, "500")
                                )
                        ))
                ),
                null,
                "admin"
        );

        // PRIME + 600 in Mumbai -> true via group
        assertTrue(evaluator.evaluate(grouped,
                new EvaluationContext("c1", "PRIME", new BigDecimal("600"), "Mumbai")).enabled());
        // PRIME + 200 in Mumbai -> false
        assertFalse(evaluator.evaluate(grouped,
                new EvaluationContext("c1", "PRIME", new BigDecimal("200"), "Mumbai")).enabled());
        // Non-member in Hyderabad -> true via top-level condition
        assertTrue(evaluator.evaluate(grouped,
                new EvaluationContext("c2", null, new BigDecimal("100"), "Hyderabad")).enabled());
    }

    @Test
    void freeDeliveryFlag_waivesDeliveryFeeInCartAndOrder() {
        JsonFileStore store = new JsonFileStore(AppConfig.createObjectMapper());
        JsonProductRepository productRepo = new JsonProductRepository(tempDir, store);
        JsonCartRepository cartRepo = new JsonCartRepository(tempDir, store);
        JsonOrderRepository orderRepo = new JsonOrderRepository(tempDir, store);
        JsonFeatureFlagRepository flagRepo = new JsonFeatureFlagRepository(tempDir, store);

        FeatureFlagService flagService = new FeatureFlagService(flagRepo, evaluator);
        flagService.ensureDefaultFlags();

        ProductService productService = new ProductService(productRepo, orderRepo);
        CartService cartService = new CartService(cartRepo, productRepo, flagService);
        OrderService orderService = new OrderService(orderRepo, cartRepo, productRepo, cartService, flagService);

        Product mug = productService.createProduct(new ProductRequest(
                "Coffee Mug", "Ceramic", "Home", new BigDecimal("400"), null, true
        ));
        Product headset = productService.createProduct(new ProductRequest(
                "Headset", "Studio", "Electronics", new BigDecimal("1200"), null, true
        ));

        UserProfile customer = new UserProfile(
                "cust-9", "Riya", "riya@test.com", UserRole.CUSTOMER, null, "Hyderabad", null, true
        );

        // Under 999 -> standard delivery fee 49.00 and express delivery eligible
        var smallCart = cartService.addItem(customer, new AddCartItemRequest(mug.getId(), 1));
        assertEquals(CartService.STANDARD_DELIVERY_FEE, smallCart.deliveryFee());
        assertFalse(smallCart.freeDeliveryApplied());
        assertTrue(smallCart.expressDeliveryEligible());

        // Over 999 -> FREE_DELIVERY waives fee to 0.00
        var bigCart = cartService.addItem(customer, new AddCartItemRequest(headset.getId(), 1));
        assertEquals(new BigDecimal("0.00"), bigCart.deliveryFee());
        assertTrue(bigCart.freeDeliveryApplied());

        Order placed = orderService.placeDemoOrder(customer);
        assertEquals(new BigDecimal("1600.00"), placed.getSubtotal());
        assertEquals(new BigDecimal("0.00"), placed.getDeliveryFee());
        assertEquals(new BigDecimal("1600.00"), placed.getTotal());
    }
}

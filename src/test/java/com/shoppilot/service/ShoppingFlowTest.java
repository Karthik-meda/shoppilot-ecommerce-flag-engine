package com.shoppilot.service;

import com.shoppilot.config.AppConfig;
import com.shoppilot.enums.OrderStatus;
import com.shoppilot.enums.UserRole;
import com.shoppilot.model.Order;
import com.shoppilot.model.Product;
import com.shoppilot.repository.JsonCartRepository;
import com.shoppilot.repository.JsonOrderRepository;
import com.shoppilot.repository.JsonProductRepository;
import com.shoppilot.service.AuthService.UserProfile;
import com.shoppilot.service.CartService.AddCartItemRequest;
import com.shoppilot.service.CartService.CartView;
import com.shoppilot.service.CartService.UpdateCartQuantityRequest;
import com.shoppilot.service.ProductService.ProductRequest;
import com.shoppilot.util.JsonFileStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.math.BigDecimal;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ShoppingFlowTest {

    @TempDir
    Path tempDir;

    private ProductService productService;
    private CartService cartService;
    private OrderService orderService;
    private UserProfile customerOne;
    private UserProfile customerTwo;
    private UserProfile adminUser;

    @BeforeEach
    void setUp() {
        JsonFileStore store = new JsonFileStore(AppConfig.createObjectMapper());
        JsonProductRepository productRepo = new JsonProductRepository(tempDir, store);
        JsonCartRepository cartRepo = new JsonCartRepository(tempDir, store);
        JsonOrderRepository orderRepo = new JsonOrderRepository(tempDir, store);

        productService = new ProductService(productRepo, orderRepo);
        cartService = new CartService(cartRepo, productRepo);
        orderService = new OrderService(orderRepo, cartRepo, productRepo, cartService);

        customerOne = new UserProfile(
                "cust-1", "Aarav", "aarav@test.com", UserRole.CUSTOMER, null, "Hyderabad", null, true
        );
        customerTwo = new UserProfile(
                "cust-2", "Priya", "priya@test.com", UserRole.CUSTOMER, null, "Bengaluru", null, true
        );
        adminUser = new UserProfile(
                "admin-1", "Admin", "admin@shoppilot.local", UserRole.ADMIN, null, null, null, true
        );
    }

    @Test
    void cart_rejectsUnavailableProductAndUpdatesQuantities() {
        Product available = productService.createProduct(new ProductRequest(
                "USB-C Cable", "Braided cable", "Accessories", new BigDecimal("350"), null, true
        ));
        Product unavailable = productService.createProduct(new ProductRequest(
                "Sold Out Dock", "Out of stock", "Accessories", new BigDecimal("1999"), null, false
        ));

        assertThrows(ValidationException.class, () ->
                cartService.addItem(customerOne, new AddCartItemRequest(unavailable.getId(), 1))
        );

        CartView view = cartService.addItem(customerOne, new AddCartItemRequest(available.getId(), 2));
        assertEquals(2, view.itemCount());
        assertEquals(new BigDecimal("700.00"), view.subtotal());
        assertEquals(CartService.STANDARD_DELIVERY_FEE, view.deliveryFee());
        assertEquals(new BigDecimal("749.00"), view.total());

        CartView updated = cartService.updateItemQuantity(
                customerOne, available.getId(), new UpdateCartQuantityRequest(3)
        );
        assertEquals(new BigDecimal("1050.00"), updated.subtotal());

        CartView emptied = cartService.removeItem(customerOne, available.getId());
        assertTrue(emptied.items().isEmpty());
        assertEquals(new BigDecimal("0.00"), emptied.total());
    }

    @Test
    void checkout_recalculatesTotalsPreservesSnapshotsAndEnforcesOwnership() {
        Product keyboard = productService.createProduct(new ProductRequest(
                "Keyboard", "Mechanical", "Electronics", new BigDecimal("2000"), null, true
        ));

        cartService.addItem(customerOne, new AddCartItemRequest(keyboard.getId(), 2));
        Order order = orderService.placeDemoOrder(customerOne);

        assertEquals(OrderStatus.PLACED, order.getStatus());
        assertEquals(OrderService.DEMO_PAYMENT_METHOD, order.getPaymentMethod());
        assertEquals(new BigDecimal("4000.00"), order.getSubtotal());
        assertEquals(CartService.STANDARD_DELIVERY_FEE, order.getDeliveryFee());
        assertEquals(new BigDecimal("4049.00"), order.getTotal());
        assertTrue(cartService.getCart(customerOne).items().isEmpty());

        // Another customer cannot view customerOne's order; owner and admin can.
        assertThrows(ForbiddenException.class, () -> orderService.getOrderById(order.getId(), customerTwo));
        assertEquals(order.getId(), orderService.getOrderById(order.getId(), customerOne).getId());
        assertEquals(order.getId(), orderService.getOrderById(order.getId(), adminUser).getId());

        // Updating product price or attempting delete preserves existing order snapshot and deactivates product.
        productService.updateProduct(keyboard.getId(), new ProductRequest(
                "Keyboard v2", "Updated", "Electronics", new BigDecimal("2500"), null, true
        ));
        var deleteResult = productService.deleteOrDeactivateProduct(keyboard.getId(), false);
        assertEquals("deactivated", deleteResult.action());
        assertFalse(productService.getProductById(keyboard.getId()).isAvailable());

        Order reloadedOrder = orderService.getOrderById(order.getId(), customerOne);
        assertEquals("Keyboard", reloadedOrder.getItems().get(0).getProductName());
        assertEquals(new BigDecimal("2000.00"), reloadedOrder.getItems().get(0).getUnitPrice());
    }

    @Test
    void checkout_rejectsEmptyCartAndUnavailableCartItems() {
        assertThrows(ValidationException.class, () -> orderService.placeDemoOrder(customerOne));

        Product lamp = productService.createProduct(new ProductRequest(
                "Desk Lamp", "LED", "Home", new BigDecimal("800"), null, true
        ));
        cartService.addItem(customerOne, new AddCartItemRequest(lamp.getId(), 1));

        // Admin marks the product unavailable before checkout completes.
        productService.deleteOrDeactivateProduct(lamp.getId(), true);

        assertThrows(ValidationException.class, () -> orderService.placeDemoOrder(customerOne));
    }
}

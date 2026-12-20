async function loadCart() {
    const contentEl = document.getElementById("cart-content");
    const stateEl = document.getElementById("cart-state");
    if (!contentEl || !stateEl) return;

    try {
        const cart = await apiRequest("/api/cart");

        if (!cart.items || !cart.items.length) {
            contentEl.classList.add("hidden");
            stateEl.innerHTML = `
                <div class="sp-card card-pad-lg center-state">
                    <h2 class="section-title">Your cart is empty</h2>
                    <p class="text-muted">Browse the ShopPilot catalogue to add available items.</p>
                    <a href="/" class="btn btn-accent">Browse Catalogue</a>
                </div>
            `;
            await refreshCartBadge();
            return;
        }

        stateEl.innerHTML = "";
        contentEl.classList.remove("hidden");

        const warningEl = document.getElementById("cart-unavailable-warning");
        warningEl.classList.toggle("hidden", !cart.hasUnavailableItems);

        const itemsContainer = document.getElementById("cart-items-list");
        itemsContainer.innerHTML = cart.items.map((item) => {
            const imgSrc = escapeHtml(resolveProductImage(item.imageUrl));
            const detailUrl = `/product.html?id=${encodeURIComponent(item.productId)}`;
            return `
                <div class="cart-item-row">
                    <div class="flex-row">
                        <img src="${imgSrc}"
                             alt="${escapeHtml(item.name)}"
                             class="cart-item-thumb"
                             onerror="this.onerror=null;this.src='${FALLBACK_PRODUCT_SVG}';">
                        <div>
                            <a href="${detailUrl}" class="fw-bold" style="text-decoration:none;color:inherit;">
                                ${escapeHtml(item.name)}
                            </a>
                            <div class="text-small text-muted">
                                ${escapeHtml(item.category)} &middot; ${formatPrice(item.unitPrice)} each
                                ${item.available ? "" : `<span class="badge badge-danger">Unavailable</span>`}
                            </div>
                        </div>
                    </div>

                    <div class="flex-row">
                        <div class="qty-stepper">
                            <button type="button"
                                    onclick="changeQuantity('${escapeHtml(item.productId)}', ${item.quantity - 1})">-</button>
                            <span>${item.quantity}</span>
                            <button type="button"
                                    ${item.available ? "" : "disabled"}
                                    onclick="changeQuantity('${escapeHtml(item.productId)}', ${item.quantity + 1})">+</button>
                        </div>
                        <div class="fw-bold text-right" style="min-width: 90px;">
                            ${formatPrice(item.lineTotal)}
                        </div>
                        <button type="button" class="btn btn-sm btn-outline-danger"
                                onclick="removeCartItem('${escapeHtml(item.productId)}')">
                            Remove
                        </button>
                    </div>
                </div>
            `;
        }).join("");

        document.getElementById("summary-subtotal").textContent = formatPrice(cart.subtotal);
        document.getElementById("summary-delivery").textContent = cart.freeDeliveryApplied
            ? "FREE (₹0.00)"
            : formatPrice(cart.deliveryFee);
        document.getElementById("summary-discount").textContent = "-" + formatPrice(cart.discount);
        document.getElementById("summary-total").textContent = formatPrice(cart.total);

        const badges = [];
        if (cart.freeDeliveryApplied) {
            badges.push(`<span class="badge badge-success">FREE_DELIVERY Active</span>`);
        }
        if (cart.expressDeliveryEligible) {
            badges.push(`<span class="badge badge-primary">EXPRESS_DELIVERY Eligible</span>`);
        }
        document.getElementById("flag-badges").innerHTML = badges.join(" ");

        await loadCheckoutFeatureFlags();

        document.getElementById("place-order-btn").disabled = Boolean(cart.hasUnavailableItems);
        await refreshCartBadge();
    } catch (error) {
        contentEl.classList.add("hidden");
        stateEl.innerHTML = `<div class="alert alert-danger">${escapeHtml(error.message)}</div>`;
    }
}

async function loadCheckoutFeatureFlags() {
    try {
        const [newUi, newPay] = await Promise.all([
            apiRequest("/api/features/NEW_CHECKOUT_UI/evaluate").catch(() => ({ enabled: false })),
            apiRequest("/api/features/NEW_PAYMENT_OPTION/evaluate").catch(() => ({ enabled: false }))
        ]);

        document.getElementById("new-checkout-banner").classList.toggle("hidden", !newUi.enabled);
        document.getElementById("beta-payment-option").classList.toggle("hidden", !newPay.enabled);
        if (!newPay.enabled) {
            document.getElementById("pay-standard").checked = true;
        }
    } catch {
        // Ignore non-fatal flag evaluation errors in UI preview.
    }
}

async function changeQuantity(productId, nextQty) {
    try {
        if (nextQty <= 0) {
            await apiRequest(`/api/cart/items/${encodeURIComponent(productId)}`, { method: "DELETE" });
            showToast("Item removed from cart.");
        } else {
            await apiRequest(`/api/cart/items/${encodeURIComponent(productId)}`, {
                method: "PUT",
                body: JSON.stringify({ quantity: nextQty })
            });
        }
        await loadCart();
    } catch (error) {
        showToast(error.message, "danger");
    }
}

async function removeCartItem(productId) {
    try {
        await apiRequest(`/api/cart/items/${encodeURIComponent(productId)}`, { method: "DELETE" });
        showToast("Item removed from cart.");
        await loadCart();
    } catch (error) {
        showToast(error.message, "danger");
    }
}

async function placeDemoOrder() {
    const btn = document.getElementById("place-order-btn");
    const errBox = document.getElementById("checkout-error");
    errBox.classList.add("hidden");
    btn.disabled = true;

    const selectedPayment =
        document.querySelector('input[name="demo-payment-method"]:checked')?.value || "Pay on demo order";

    try {
        const order = await apiRequest("/api/orders", {
            method: "POST",
            body: JSON.stringify({ paymentMethod: selectedPayment })
        });
        window.location.href = `/orders.html?placed=${encodeURIComponent(order.id)}`;
    } catch (error) {
        errBox.textContent = error.message;
        errBox.classList.remove("hidden");
        btn.disabled = false;
    }
}

document.addEventListener("shoppilot:auth-ready", async (event) => {
    const user = event.detail;
    if (!user) {
        window.location.href = "/login.html?next=/cart.html";
        return;
    }
    if (user.role !== "CUSTOMER") {
        document.getElementById("cart-state").innerHTML = `
            <div class="sp-card card-pad-lg center-state">
                <h2 class="section-title">Customer Account Required</h2>
                <p class="text-muted">Demo checkout is available for customer accounts only.</p>
                <a href="/admin/dashboard.html" class="btn btn-outline-primary">Back to Admin Panel</a>
            </div>
        `;
        return;
    }

    document.getElementById("place-order-btn").addEventListener("click", placeDemoOrder);
    await loadCart();
});

async function loadCart() {
    const contentEl = document.getElementById("cart-content");
    const stateEl = document.getElementById("cart-state");
    if (!contentEl || !stateEl) return;

    try {
        const cart = await apiRequest("/api/cart");

        if (!cart.items || !cart.items.length) {
            contentEl.classList.add("d-none");
            stateEl.innerHTML = `
                <div class="sp-card p-5 text-center">
                    <h2 class="h5 fw-semibold mb-2">Your cart is empty</h2>
                    <p class="text-secondary mb-3">Browse the ShopPilot catalogue to add available items.</p>
                    <a href="/" class="btn btn-accent">Browse Catalogue</a>
                </div>
            `;
            await refreshCartBadge();
            return;
        }

        stateEl.innerHTML = "";
        contentEl.classList.remove("d-none");

        const warningEl = document.getElementById("cart-unavailable-warning");
        if (cart.hasUnavailableItems) {
            warningEl.classList.remove("d-none");
        } else {
            warningEl.classList.add("d-none");
        }

        const itemsContainer = document.getElementById("cart-items-list");
        itemsContainer.innerHTML = cart.items.map((item) => {
            const imgSrc = escapeHtml(resolveProductImage(item.imageUrl));
            const detailUrl = `/product.html?id=${encodeURIComponent(item.productId)}`;
            return `
                <div class="d-flex flex-wrap align-items-center justify-content-between gap-3 py-3 border-bottom">
                    <div class="d-flex align-items-center gap-3">
                        <img src="${imgSrc}"
                             alt="${escapeHtml(item.name)}"
                             class="rounded border"
                             style="width: 72px; height: 54px; object-fit: cover;"
                             onerror="this.onerror=null;this.src='${FALLBACK_PRODUCT_SVG}';">
                        <div>
                            <a href="${detailUrl}" class="fw-semibold text-decoration-none text-dark">
                                ${escapeHtml(item.name)}
                            </a>
                            <div class="small text-secondary">
                                ${escapeHtml(item.category)} &middot; ${formatPrice(item.unitPrice)} each
                                ${item.available
                                    ? ""
                                    : `<span class="badge text-bg-danger ms-2">Unavailable</span>`}
                            </div>
                        </div>
                    </div>

                    <div class="d-flex align-items-center gap-3">
                        <div class="input-group input-group-sm" style="width: 112px;">
                            <button type="button" class="btn btn-outline-secondary"
                                    onclick="changeQuantity('${escapeHtml(item.productId)}', ${item.quantity - 1})">-</button>
                            <span class="form-control text-center bg-white">${item.quantity}</span>
                            <button type="button" class="btn btn-outline-secondary"
                                    ${item.available ? "" : "disabled"}
                                    onclick="changeQuantity('${escapeHtml(item.productId)}', ${item.quantity + 1})">+</button>
                        </div>
                        <div class="fw-semibold text-end" style="min-width: 96px;">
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
            badges.push(`<span class="badge text-bg-success">FREE_DELIVERY Active</span>`);
        }
        if (cart.expressDeliveryEligible) {
            badges.push(`<span class="badge text-bg-primary">EXPRESS_DELIVERY Eligible</span>`);
        }
        document.getElementById("flag-badges").innerHTML = badges.join("");

        await loadCheckoutFeatureFlags();

        const checkoutBtn = document.getElementById("place-order-btn");
        checkoutBtn.disabled = Boolean(cart.hasUnavailableItems);

        await refreshCartBadge();
    } catch (error) {
        contentEl.classList.add("d-none");
        stateEl.innerHTML = `<div class="alert alert-danger">${escapeHtml(error.message)}</div>`;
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

async function loadCheckoutFeatureFlags() {
    try {
        const [newUi, newPay] = await Promise.all([
            apiRequest("/api/features/NEW_CHECKOUT_UI/evaluate").catch(() => ({ enabled: false })),
            apiRequest("/api/features/NEW_PAYMENT_OPTION/evaluate").catch(() => ({ enabled: false }))
        ]);

        const uiBanner = document.getElementById("new-checkout-banner");
        uiBanner.classList.toggle("d-none", !newUi.enabled);

        const betaPay = document.getElementById("beta-payment-option");
        betaPay.classList.toggle("d-none", !newPay.enabled);
        if (!newPay.enabled) {
            document.getElementById("pay-standard").checked = true;
        }
    } catch {
        // Ignore non-fatal flag evaluation errors in UI preview.
    }
}

async function placeDemoOrder() {
    const btn = document.getElementById("place-order-btn");
    const errBox = document.getElementById("checkout-error");
    errBox.classList.add("d-none");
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
        errBox.classList.remove("d-none");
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
            <div class="sp-card p-5 text-center">
                <h2 class="h5 fw-semibold mb-2">Customer Account Required</h2>
                <p class="text-secondary mb-3">Demo checkout is available for customer accounts only.</p>
                <a href="/admin/products.html" class="btn btn-outline-primary">Back to Admin Panel</a>
            </div>
        `;
        return;
    }

    document.getElementById("place-order-btn").addEventListener("click", placeDemoOrder);
    await loadCart();
});

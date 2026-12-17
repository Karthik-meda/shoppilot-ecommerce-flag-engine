async function loadOrders() {
    const stateEl = document.getElementById("orders-state");
    const listEl = document.getElementById("orders-list");
    if (!stateEl || !listEl) return;

    const params = new URLSearchParams(window.location.search);
    const placedId = params.get("placed");
    if (placedId) {
        const banner = document.getElementById("order-placed-banner");
        document.getElementById("placed-order-id").textContent = placedId;
        banner.classList.remove("d-none");
    }

    try {
        const orders = await apiRequest("/api/orders");
        if (!orders.length) {
            listEl.innerHTML = "";
            stateEl.innerHTML = `
                <div class="sp-card p-5 text-center">
                    <h2 class="h5 fw-semibold mb-2">No orders placed yet</h2>
                    <p class="text-secondary mb-3">Add products to your cart and complete a demo checkout.</p>
                    <a href="/" class="btn btn-accent">Shop Catalogue</a>
                </div>
            `;
            return;
        }

        stateEl.innerHTML = "";
        listEl.innerHTML = orders.map((order) => `
            <div class="sp-card p-4 mb-3">
                <div class="d-flex flex-wrap justify-content-between align-items-center gap-2 pb-3 mb-3 border-bottom">
                    <div>
                        <div class="fw-bold">Order <code>${escapeHtml(order.id)}</code></div>
                        <div class="small text-secondary">
                            Placed on ${escapeHtml(order.createdAt ? order.createdAt.replace("T", " ").slice(0, 19) : "")}
                            &middot; ${escapeHtml(order.paymentMethod || "Pay on demo order")}
                        </div>
                    </div>
                    <span class="badge text-bg-success">${escapeHtml(order.status)}</span>
                </div>

                <div class="table-responsive mb-3">
                    <table class="table table-sm align-middle mb-0">
                        <thead>
                            <tr>
                                <th>Item</th>
                                <th class="text-end">Unit Price</th>
                                <th class="text-end">Qty</th>
                                <th class="text-end">Line Total</th>
                            </tr>
                        </thead>
                        <tbody>
                            ${order.items.map((item) => `
                                <tr>
                                    <td>${escapeHtml(item.productName)}</td>
                                    <td class="text-end">${formatPrice(item.unitPrice)}</td>
                                    <td class="text-end">${item.quantity}</td>
                                    <td class="text-end fw-semibold">${formatPrice(item.lineTotal)}</td>
                                </tr>
                            `).join("")}
                        </tbody>
                    </table>
                </div>

                <div class="d-flex flex-wrap justify-content-end gap-4 small pt-2 border-top">
                    <span>Subtotal: <strong>${formatPrice(order.subtotal)}</strong></span>
                    <span>Delivery: <strong>${formatPrice(order.deliveryFee)}</strong></span>
                    <span>Discount: <strong>-${formatPrice(order.discount)}</strong></span>
                    <span class="fs-6 text-primary">Total: <strong>${formatPrice(order.total)}</strong></span>
                </div>
            </div>
        `).join("");
    } catch (error) {
        stateEl.innerHTML = `<div class="alert alert-danger">${escapeHtml(error.message)}</div>`;
    }
}

document.addEventListener("shoppilot:auth-ready", async (event) => {
    const user = event.detail;
    if (!user) {
        window.location.href = "/login.html?next=/orders.html";
        return;
    }
    if (user.role !== "CUSTOMER") {
        document.getElementById("orders-state").innerHTML = `
            <div class="sp-card p-5 text-center">
                <h2 class="h5 fw-semibold mb-2">Customer Account Required</h2>
                <p class="text-secondary mb-3">Order history belongs to customer accounts.</p>
                <a href="/admin/products.html" class="btn btn-outline-primary">Back to Admin Panel</a>
            </div>
        `;
        return;
    }

    await loadOrders();
});

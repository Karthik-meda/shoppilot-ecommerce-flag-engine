async function loadOrders() {
    const stateEl = document.getElementById("orders-state");
    const listEl = document.getElementById("orders-list");
    if (!stateEl || !listEl) return;

    const params = new URLSearchParams(window.location.search);
    const placedId = params.get("placed");
    if (placedId) {
        const banner = document.getElementById("order-placed-banner");
        document.getElementById("placed-order-id").textContent = placedId;
        banner.classList.remove("hidden");
    }

    try {
        const orders = await apiRequest("/api/orders");
        if (!orders.length) {
            listEl.innerHTML = "";
            stateEl.innerHTML = `
                <div class="sp-card card-pad-lg center-state">
                    <h2 class="section-title">No orders placed yet</h2>
                    <p class="text-muted">Add products to your cart and complete a demo checkout.</p>
                    <a href="/" class="btn btn-accent">Shop Catalogue</a>
                </div>
            `;
            return;
        }

        stateEl.innerHTML = "";
        listEl.innerHTML = orders.map((order) => `
            <article class="sp-card order-card">
                <div class="order-header">
                    <div>
                        <div class="fw-bold">Order <code>${escapeHtml(order.id)}</code></div>
                        <div class="text-small text-muted">
                            Placed on ${escapeHtml(order.createdAt ? order.createdAt.replace("T", " ").slice(0, 19) : "")}
                            &middot; ${escapeHtml(order.paymentMethod || "Pay on demo order")}
                        </div>
                    </div>
                    <span class="badge badge-success">${escapeHtml(order.status)}</span>
                </div>

                <div class="table-wrap">
                    <table class="sp-table">
                        <thead>
                            <tr>
                                <th>Item</th>
                                <th class="text-right">Unit Price</th>
                                <th class="text-right">Qty</th>
                                <th class="text-right">Line Total</th>
                            </tr>
                        </thead>
                        <tbody>
                            ${order.items.map((item) => `
                                <tr>
                                    <td>${escapeHtml(item.productName)}</td>
                                    <td class="text-right">${formatPrice(item.unitPrice)}</td>
                                    <td class="text-right">${item.quantity}</td>
                                    <td class="text-right fw-bold">${formatPrice(item.lineTotal)}</td>
                                </tr>
                            `).join("")}
                        </tbody>
                    </table>
                </div>

                <div class="order-totals">
                    <span>Subtotal: <strong>${formatPrice(order.subtotal)}</strong></span>
                    <span>Delivery: <strong>${formatPrice(order.deliveryFee)}</strong></span>
                    <span>Discount: <strong>-${formatPrice(order.discount)}</strong></span>
                    <span class="fw-bold" style="color:var(--sp-accent);">Total: ${formatPrice(order.total)}</span>
                </div>
            </article>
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
            <div class="sp-card card-pad-lg center-state">
                <h2 class="section-title">Customer Account Required</h2>
                <p class="text-muted">Order history belongs to customer accounts.</p>
                <a href="/admin/dashboard.html" class="btn btn-outline-primary">Back to Admin Panel</a>
            </div>
        `;
        return;
    }

    await loadOrders();
});

async function loadHealthBadge() {
    const badge = document.getElementById("health-badge");
    if (!badge) return;

    try {
        const data = await apiRequest("/health");
        badge.className = "badge text-bg-success";
        badge.textContent = `API ${data.status || "UP"}`;
    } catch {
        badge.className = "badge text-bg-danger";
        badge.textContent = "API Offline";
    }
}

async function loadCatalogue() {
    const grid = document.getElementById("product-grid");
    const stateBox = document.getElementById("catalogue-state");
    const countLabel = document.getElementById("catalogue-count");
    if (!grid || !stateBox) return;

    stateBox.innerHTML = `
        <div class="text-center py-5 text-secondary">
            <div class="spinner-border text-primary mb-2" role="status"></div>
            <div>Loading available products...</div>
        </div>
    `;
    grid.innerHTML = "";

    try {
        const products = await apiRequest("/api/products");
        if (countLabel) {
            countLabel.textContent = `${products.length} item${products.length === 1 ? "" : "s"}`;
        }

        if (!products.length) {
            stateBox.innerHTML = `
                <div class="sp-card p-5 text-center">
                    <h2 class="h5 fw-semibold mb-2">No products available yet</h2>
                    <p class="text-secondary mb-3">
                        Add products from the Admin Products page and refresh to see them here.
                    </p>
                    <a href="/admin/products.html" class="btn btn-accent">Go to Admin Products</a>
                </div>
            `;
            return;
        }

        stateBox.innerHTML = "";
        grid.innerHTML = products.map((product) => {
            const imgSrc = escapeHtml(resolveProductImage(product.imageUrl));
            const detailUrl = `/product.html?id=${encodeURIComponent(product.id)}`;
            return `
                <div class="col-12 col-sm-6 col-lg-4 col-xl-3">
                    <div class="card sp-card product-card h-100">
                        <div class="product-img-wrap">
                            <img src="${imgSrc}"
                                 alt="${escapeHtml(product.name)}"
                                 onerror="this.onerror=null;this.src='${FALLBACK_PRODUCT_SVG}';">
                        </div>
                        <div class="card-body d-flex flex-column">
                            <div class="d-flex justify-content-between align-items-start gap-2 mb-2">
                                <span class="badge text-bg-light border text-secondary">${escapeHtml(product.category)}</span>
                                <span class="badge ${product.available ? "text-bg-success" : "text-bg-secondary"}">
                                    ${product.available ? "In Stock" : "Unavailable"}
                                </span>
                            </div>
                            <h2 class="h6 fw-semibold mb-1">${escapeHtml(product.name)}</h2>
                            <p class="small text-secondary flex-grow-1 mb-3">
                                ${escapeHtml(product.description || "No description provided.")}
                            </p>
                            <div class="d-flex justify-content-between align-items-center pt-2 border-top">
                                <span class="product-price fs-5">${formatPrice(product.price)}</span>
                                <a href="${detailUrl}" class="btn btn-sm btn-outline-primary">View Details</a>
                            </div>
                        </div>
                    </div>
                </div>
            `;
        }).join("");
    } catch (error) {
        stateBox.innerHTML = `
            <div class="alert alert-danger" role="alert">
                Failed to load product catalogue: ${escapeHtml(error.message)}
            </div>
        `;
    }
}

async function loadProductDetail() {
    const container = document.getElementById("product-detail-container");
    if (!container) return;

    const params = new URLSearchParams(window.location.search);
    const id = params.get("id");
    if (!id) {
        container.innerHTML = `
            <div class="alert alert-warning">
                Missing product ID. <a href="/" class="alert-link">Return to catalogue</a>.
            </div>
        `;
        return;
    }

    try {
        const product = await apiRequest(`/api/products/${encodeURIComponent(id)}`);
        const imgSrc = escapeHtml(resolveProductImage(product.imageUrl));
        container.innerHTML = `
            <div class="sp-card p-4 p-md-5">
                <div class="row g-4 align-items-start">
                    <div class="col-md-5">
                        <img class="product-detail-img"
                             src="${imgSrc}"
                             alt="${escapeHtml(product.name)}"
                             onerror="this.onerror=null;this.src='${FALLBACK_PRODUCT_SVG}';">
                    </div>
                    <div class="col-md-7">
                        <div class="d-flex flex-wrap gap-2 mb-2">
                            <span class="badge text-bg-light border text-secondary">${escapeHtml(product.category)}</span>
                            <span class="badge ${product.available ? "text-bg-success" : "text-bg-secondary"}">
                                ${product.available ? "Available" : "Currently Unavailable"}
                            </span>
                        </div>
                        <h1 class="h2 fw-bold mb-2">${escapeHtml(product.name)}</h1>
                        <div class="product-price fs-3 mb-3">${formatPrice(product.price)}</div>
                        <p class="text-secondary mb-4">
                            ${escapeHtml(product.description || "No description provided.")}
                        </p>
                        <div class="small text-muted mb-4">
                            Product ID: <code>${escapeHtml(product.id)}</code>
                        </div>
                        <div class="d-flex flex-wrap gap-2">
                            <a href="/" class="btn btn-outline-secondary">Back to Catalogue</a>
                            <button type="button" class="btn btn-accent" disabled title="Cart is added in Phase 4">
                                Add to Cart (Coming in Phase 4)
                            </button>
                        </div>
                    </div>
                </div>
            </div>
        `;
    } catch (error) {
        container.innerHTML = `
            <div class="alert alert-danger">
                ${escapeHtml(error.message)}. <a href="/" class="alert-link">Back to catalogue</a>.
            </div>
        `;
    }
}

document.addEventListener("DOMContentLoaded", () => {
    loadHealthBadge();
    loadCatalogue();
    loadProductDetail();
});

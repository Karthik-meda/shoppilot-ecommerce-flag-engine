let categoriesLoaded = false;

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

function getFilterParams() {
    const q = document.getElementById("filter-query")?.value.trim() || "";
    const category = document.getElementById("filter-category")?.value.trim() || "";
    const minPrice = document.getElementById("filter-min-price")?.value.trim() || "";
    const maxPrice = document.getElementById("filter-max-price")?.value.trim() || "";
    const sort = document.getElementById("filter-sort")?.value.trim() || "";

    const params = new URLSearchParams();
    if (q) params.set("q", q);
    if (category) params.set("category", category);
    if (minPrice) params.set("minPrice", minPrice);
    if (maxPrice) params.set("maxPrice", maxPrice);
    if (sort) params.set("sort", sort);
    return params;
}

function populateCategoryOptions(products) {
    const select = document.getElementById("filter-category");
    if (!select || categoriesLoaded) return;

    const currentValue = select.value;
    const categories = Array.from(new Set(products.map((p) => p.category).filter(Boolean))).sort();
    select.innerHTML = `<option value="">All Categories</option>` +
        categories.map((cat) => `<option value="${escapeHtml(cat)}">${escapeHtml(cat)}</option>`).join("");
    select.value = currentValue;
    categoriesLoaded = true;
}

async function addToCart(productId, quantity = 1) {
    if (!window.shopPilotUser) {
        window.location.href = `/login.html?next=${encodeURIComponent(window.location.pathname + window.location.search)}`;
        return;
    }
    if (window.shopPilotUser.role !== "CUSTOMER") {
        showToast("Only customer accounts can add items to a shopping cart.", "danger");
        return;
    }

    try {
        await apiRequest("/api/cart/items", {
            method: "POST",
            body: JSON.stringify({ productId, quantity })
        });
        await refreshCartBadge();
        showToast("Added to your cart.");
    } catch (error) {
        showToast(error.message, "danger");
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
            <div>Loading products...</div>
        </div>
    `;
    grid.innerHTML = "";

    const params = getFilterParams();
    const hasFilters = Array.from(params.keys()).length > 0;
    const endpoint = hasFilters ? `/api/products/search?${params.toString()}` : "/api/products";

    try {
        const products = await apiRequest(endpoint);
        if (!hasFilters) {
            populateCategoryOptions(products);
        }

        if (countLabel) {
            countLabel.textContent = `${products.length} item${products.length === 1 ? "" : "s"}`;
        }

        if (!products.length) {
            stateBox.innerHTML = `
                <div class="sp-card p-5 text-center">
                    <h2 class="h5 fw-semibold mb-2">
                        ${hasFilters ? "No matching products found" : "No products available yet"}
                    </h2>
                    <p class="text-secondary mb-3">
                        ${hasFilters
                            ? "Try adjusting your search keywords, category, or price range."
                            : "Check back soon or sign in as an administrator to add items."}
                    </p>
                    ${hasFilters
                        ? `<button type="button" class="btn btn-outline-primary" onclick="clearCatalogueFilters()">Clear Filters</button>`
                        : ""}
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
                            <div class="pt-2 border-top">
                                <div class="d-flex justify-content-between align-items-center mb-2">
                                    <span class="product-price fs-5">${formatPrice(product.price)}</span>
                                    <a href="${detailUrl}" class="btn btn-sm btn-outline-secondary">Details</a>
                                </div>
                                <button type="button"
                                        class="btn btn-sm btn-accent w-100"
                                        ${product.available ? "" : "disabled"}
                                        onclick="addToCart('${escapeHtml(product.id)}', 1)">
                                    ${product.available ? "Add to Cart" : "Unavailable"}
                                </button>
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

function clearCatalogueFilters() {
    const form = document.getElementById("catalogue-filter-form");
    if (form) {
        form.reset();
    }
    loadCatalogue();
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
                        <div class="d-flex flex-wrap align-items-center gap-2">
                            <a href="/" class="btn btn-outline-secondary">Back to Catalogue</a>
                            <div class="input-group" style="width: 120px;">
                                <span class="input-group-text">Qty</span>
                                <input id="detail-qty" type="number" class="form-control" value="1" min="1" max="50"
                                       ${product.available ? "" : "disabled"}>
                            </div>
                            <button id="detail-add-btn" type="button" class="btn btn-accent"
                                    ${product.available ? "" : "disabled"}>
                                ${product.available ? "Add to Cart" : "Unavailable"}
                            </button>
                        </div>
                    </div>
                </div>
            </div>
        `;

        const addBtn = document.getElementById("detail-add-btn");
        if (addBtn && product.available) {
            addBtn.addEventListener("click", () => {
                const qty = Math.max(1, parseInt(document.getElementById("detail-qty").value || "1", 10));
                addToCart(product.id, qty);
            });
        }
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

    const filterForm = document.getElementById("catalogue-filter-form");
    if (filterForm) {
        filterForm.addEventListener("submit", (event) => {
            event.preventDefault();
            loadCatalogue();
        });
        document.getElementById("filter-category")?.addEventListener("change", loadCatalogue);
        document.getElementById("filter-sort")?.addEventListener("change", loadCatalogue);
        document.getElementById("clear-filters-btn")?.addEventListener("click", clearCatalogueFilters);
    }

    loadCatalogue();
    loadProductDetail();
});

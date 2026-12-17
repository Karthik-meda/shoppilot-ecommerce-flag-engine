let cachedProducts = [];
let pendingDeleteId = null;

function renderSummaryMetrics(products) {
    const total = products.length;
    const available = products.filter((p) => p.available).length;
    const unavailable = total - available;

    document.getElementById("metric-total-products").textContent = String(total);
    document.getElementById("metric-available-products").textContent = String(available);
    document.getElementById("metric-unavailable-products").textContent = String(unavailable);
}

function renderProductsTable(products) {
    const tbody = document.getElementById("admin-products-tbody");
    const emptyBox = document.getElementById("admin-products-empty");

    if (!products.length) {
        tbody.innerHTML = "";
        emptyBox.classList.remove("d-none");
        return;
    }

    emptyBox.classList.add("d-none");
    tbody.innerHTML = products.map((product) => `
        <tr>
            <td>
                <div class="fw-semibold">${escapeHtml(product.name)}</div>
                <div class="small text-secondary text-truncate" style="max-width: 260px;">
                    ${escapeHtml(product.description || "No description")}
                </div>
            </td>
            <td><span class="badge text-bg-light border text-secondary">${escapeHtml(product.category)}</span></td>
            <td class="fw-semibold">${formatPrice(product.price)}</td>
            <td>
                <span class="badge ${product.available ? "text-bg-success" : "text-bg-secondary"}">
                    ${product.available ? "Available" : "Unavailable"}
                </span>
            </td>
            <td class="small text-secondary">${escapeHtml(product.updatedAt ? product.updatedAt.replace("T", " ").slice(0, 19) : "")}</td>
            <td class="text-end text-nowrap">
                <button type="button"
                        class="btn btn-sm btn-outline-primary me-1"
                        onclick="openEditModal('${escapeHtml(product.id)}')">
                    Edit
                </button>
                <button type="button"
                        class="btn btn-sm ${product.available ? "btn-outline-warning" : "btn-outline-success"} me-1"
                        onclick="toggleAvailability('${escapeHtml(product.id)}')">
                    ${product.available ? "Deactivate" : "Activate"}
                </button>
                <button type="button"
                        class="btn btn-sm btn-outline-danger"
                        onclick="openDeleteModal('${escapeHtml(product.id)}')">
                    Delete
                </button>
            </td>
        </tr>
    `).join("");
}

async function loadAdminProducts() {
    const errorBox = document.getElementById("admin-products-error");
    errorBox.classList.add("d-none");

    try {
        cachedProducts = await apiRequest("/api/admin/products");
        renderSummaryMetrics(cachedProducts);
        renderProductsTable(cachedProducts);
    } catch (error) {
        errorBox.textContent = "Failed to load products: " + error.message;
        errorBox.classList.remove("d-none");
    }
}

function openCreateModal() {
    document.getElementById("product-modal-title").textContent = "Add Product";
    document.getElementById("product-id").value = "";
    document.getElementById("product-form").reset();
    document.getElementById("product-available").checked = true;
    document.getElementById("product-form-error").classList.add("d-none");
    bootstrap.Modal.getOrCreateInstance(document.getElementById("productModal")).show();
}

function openEditModal(id) {
    const product = cachedProducts.find((p) => p.id === id);
    if (!product) return;

    document.getElementById("product-modal-title").textContent = "Edit Product";
    document.getElementById("product-id").value = product.id;
    document.getElementById("product-name").value = product.name;
    document.getElementById("product-category").value = product.category;
    document.getElementById("product-price").value = product.price;
    document.getElementById("product-description").value = product.description || "";
    document.getElementById("product-image-url").value = product.imageUrl || "";
    document.getElementById("product-available").checked = Boolean(product.available);
    document.getElementById("product-form-error").classList.add("d-none");

    bootstrap.Modal.getOrCreateInstance(document.getElementById("productModal")).show();
}

async function handleProductSubmit(event) {
    event.preventDefault();
    const errorEl = document.getElementById("product-form-error");
    errorEl.classList.add("d-none");

    const id = document.getElementById("product-id").value.trim();
    const payload = {
        name: document.getElementById("product-name").value,
        category: document.getElementById("product-category").value,
        price: Number(document.getElementById("product-price").value),
        description: document.getElementById("product-description").value,
        imageUrl: document.getElementById("product-image-url").value,
        available: document.getElementById("product-available").checked
    };

    try {
        if (id) {
            await apiRequest(`/api/admin/products/${encodeURIComponent(id)}`, {
                method: "PUT",
                body: JSON.stringify(payload)
            });
            showToast("Product updated successfully.");
        } else {
            await apiRequest("/api/admin/products", {
                method: "POST",
                body: JSON.stringify(payload)
            });
            showToast("Product added to catalogue.");
        }

        bootstrap.Modal.getOrCreateInstance(document.getElementById("productModal")).hide();
        await loadAdminProducts();
    } catch (error) {
        errorEl.textContent = error.message;
        errorEl.classList.remove("d-none");
    }
}

async function toggleAvailability(id) {
    const product = cachedProducts.find((p) => p.id === id);
    if (!product) return;

    try {
        const nextAvailable = !product.available;
        await apiRequest(`/api/admin/products/${encodeURIComponent(id)}`, {
            method: "PUT",
            body: JSON.stringify({
                name: product.name,
                description: product.description,
                category: product.category,
                price: product.price,
                imageUrl: product.imageUrl,
                available: nextAvailable
            })
        });
        showToast(nextAvailable ? "Product activated." : "Product marked unavailable.");
        await loadAdminProducts();
    } catch (error) {
        showToast(error.message, "danger");
    }
}

function openDeleteModal(id) {
    const product = cachedProducts.find((p) => p.id === id);
    if (!product) return;

    pendingDeleteId = id;
    document.getElementById("delete-product-name").textContent = product.name;
    bootstrap.Modal.getOrCreateInstance(document.getElementById("deleteModal")).show();
}

async function confirmDelete(deactivateOnly) {
    if (!pendingDeleteId) return;

    try {
        const suffix = deactivateOnly ? "?deactivate=true" : "";
        await apiRequest(`/api/admin/products/${encodeURIComponent(pendingDeleteId)}${suffix}`, {
            method: "DELETE"
        });
        bootstrap.Modal.getOrCreateInstance(document.getElementById("deleteModal")).hide();
        showToast(deactivateOnly ? "Product marked unavailable." : "Product deleted.");
        pendingDeleteId = null;
        await loadAdminProducts();
    } catch (error) {
        showToast(error.message, "danger");
    }
}

document.addEventListener("DOMContentLoaded", async () => {
    const user = await fetchCurrentUser();
    if (!user) {
        window.location.href = "/login.html?next=/admin/products.html";
        return;
    }

    if (user.role !== "ADMIN") {
        document.getElementById("admin-access-denied").classList.remove("d-none");
        return;
    }

    document.getElementById("admin-shell").classList.remove("d-none");
    document.getElementById("admin-user-label").textContent = user.displayName;
    document.getElementById("admin-logout-btn").addEventListener("click", logoutUser);
    document.getElementById("open-create-btn").addEventListener("click", openCreateModal);
    document.getElementById("product-form").addEventListener("submit", handleProductSubmit);
    document.getElementById("confirm-delete-btn").addEventListener("click", () => confirmDelete(false));
    document.getElementById("confirm-deactivate-btn").addEventListener("click", () => confirmDelete(true));
    loadAdminProducts();
});

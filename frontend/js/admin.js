let cachedProducts = [];
let pendingDeleteId = null;
let cachedFlags = [];

// ---------------- Products Page ----------------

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
        const result = await apiRequest(`/api/admin/products/${encodeURIComponent(pendingDeleteId)}${suffix}`, {
            method: "DELETE"
        });
        bootstrap.Modal.getOrCreateInstance(document.getElementById("deleteModal")).hide();
        showToast(result.action === "deactivated" ? "Product marked unavailable." : "Product deleted.");
        pendingDeleteId = null;
        await loadAdminProducts();
    } catch (error) {
        showToast(error.message, "danger");
    }
}

// ---------------- Dashboard Page ----------------

async function loadDashboard() {
    const errorBox = document.getElementById("dash-error");
    errorBox.classList.add("d-none");

    try {
        const data = await apiRequest("/api/admin/dashboard");
        document.getElementById("dash-total-products").textContent = String(data.totalProducts);
        document.getElementById("dash-available-products").textContent = String(data.availableProducts);
        document.getElementById("dash-total-orders").textContent = String(data.totalOrders);
        document.getElementById("dash-total-flags").textContent = String(data.configuredFlags);

        const tbody = document.getElementById("dash-recent-orders");
        const emptyEl = document.getElementById("dash-orders-empty");
        if (!data.recentOrders || !data.recentOrders.length) {
            tbody.innerHTML = "";
            emptyEl.classList.remove("d-none");
            return;
        }
        emptyEl.classList.add("d-none");
        tbody.innerHTML = data.recentOrders.map((order) => `
            <tr>
                <td><code>${escapeHtml(order.id)}</code></td>
                <td class="small">${escapeHtml(order.customerId)}</td>
                <td>${order.items ? order.items.length : 0}</td>
                <td class="fw-semibold">${formatPrice(order.total)}</td>
                <td><span class="badge text-bg-success">${escapeHtml(order.status)}</span></td>
                <td class="small text-secondary">${escapeHtml(order.createdAt ? order.createdAt.replace("T", " ").slice(0, 19) : "")}</td>
            </tr>
        `).join("");
    } catch (error) {
        errorBox.textContent = "Failed to load dashboard metrics: " + error.message;
        errorBox.classList.remove("d-none");
    }
}

// ---------------- Feature Flags & Rule Builder ----------------

const DEFAULT_OPERATOR_BY_TYPE = {
    MEMBERSHIP: "IN",
    MIN_ORDER_AMOUNT: "GTE",
    LOCATION: "IN",
    PERCENTAGE: "ROLLOUT"
};

const OPERATORS_BY_TYPE = {
    MEMBERSHIP: ["IN", "EQUALS"],
    MIN_ORDER_AMOUNT: ["GTE", "GT"],
    LOCATION: ["IN", "EQUALS"],
    PERCENTAGE: ["ROLLOUT"]
};

const PLACEHOLDER_BY_TYPE = {
    MEMBERSHIP: "e.g. PRIME,VIP",
    MIN_ORDER_AMOUNT: "e.g. 999",
    LOCATION: "e.g. Hyderabad,Bengaluru",
    PERCENTAGE: "0 - 100 (e.g. 30)"
};

async function loadFeatureFlags() {
    const errorBox = document.getElementById("admin-flags-error");
    errorBox.classList.add("d-none");

    try {
        cachedFlags = await apiRequest("/api/admin/flags");
        renderFlagsTable(cachedFlags);
        populatePreviewFlagSelector(cachedFlags);
    } catch (error) {
        errorBox.textContent = "Failed to load feature flags: " + error.message;
        errorBox.classList.remove("d-none");
    }
}

function renderFlagsTable(flags) {
    const tbody = document.getElementById("admin-flags-tbody");
    tbody.innerHTML = flags.map((flag) => `
        <tr>
            <td>
                <div class="fw-bold"><code>${escapeHtml(flag.key)}</code> &middot; ${escapeHtml(flag.name)}</div>
                <div class="small text-secondary">${escapeHtml(flag.description || "")}</div>
            </td>
            <td>
                <div class="form-check form-switch m-0">
                    <input class="form-check-input" type="checkbox" role="switch"
                           ${flag.enabled ? "checked" : ""}
                           aria-label="Toggle ${escapeHtml(flag.key)}"
                           onchange="toggleGlobalFlag('${escapeHtml(flag.id)}', this.checked)">
                    <span class="badge ${flag.enabled ? "text-bg-success" : "text-bg-danger"} ms-1">
                        ${flag.enabled ? "ON" : "OFF"}
                    </span>
                </div>
            </td>
            <td class="small">${escapeHtml(flag.ruleSummary)}</td>
            <td class="small text-secondary">${escapeHtml(flag.updatedAt ? flag.updatedAt.replace("T", " ").slice(0, 19) : "")}</td>
            <td class="text-end text-nowrap">
                <button type="button" class="btn btn-sm btn-outline-primary me-1"
                        onclick="openEditFlagModal('${escapeHtml(flag.id)}')">
                    Edit Rules
                </button>
                <button type="button" class="btn btn-sm btn-outline-secondary"
                        onclick="selectFlagForPreview('${escapeHtml(flag.key)}')">
                    Preview
                </button>
            </td>
        </tr>
    `).join("");
}

function populatePreviewFlagSelector(flags) {
    const select = document.getElementById("preview-flag-key");
    if (!select) return;
    const current = select.value;
    select.innerHTML = flags.map((f) =>
        `<option value="${escapeHtml(f.key)}">${escapeHtml(f.key)} (${escapeHtml(f.name)})</option>`
    ).join("");
    if (current && flags.some((f) => f.key === current)) {
        select.value = current;
    }
}

function selectFlagForPreview(flagKey) {
    const select = document.getElementById("preview-flag-key");
    if (select) {
        select.value = flagKey;
        select.scrollIntoView({ behavior: "smooth", block: "center" });
    }
}

async function toggleGlobalFlag(id, nextEnabled) {
    try {
        await apiRequest(`/api/admin/flags/${encodeURIComponent(id)}`, {
            method: "PUT",
            body: JSON.stringify({ enabled: nextEnabled })
        });
        showToast(nextEnabled ? "Feature flag enabled." : "Feature flag disabled (kill switch off).");
        await Promise.all([loadFeatureFlags(), loadAuditLogs()]);
    } catch (error) {
        showToast(error.message, "danger");
        await loadFeatureFlags();
    }
}

function updateRuleEmptyHint() {
    const list = document.getElementById("rule-conditions-list");
    const hint = document.getElementById("rule-empty-hint");
    hint.classList.toggle("d-none", list.children.length > 0);
}

function addConditionRow(condition = { type: "LOCATION", operator: "IN", value: "" }) {
    const list = document.getElementById("rule-conditions-list");
    const row = document.createElement("div");
    row.className = "row g-2 align-items-center bg-white border rounded p-2 rule-condition-row";

    const type = condition.type || "LOCATION";
    const allowedOps = OPERATORS_BY_TYPE[type] || ["EQUALS"];
    const selectedOp = allowedOps.includes(condition.operator) ? condition.operator : allowedOps[0];

    row.innerHTML = `
        <div class="col-md-4">
            <select class="form-select form-select-sm cond-type">
                <option value="MEMBERSHIP" ${type === "MEMBERSHIP" ? "selected" : ""}>Membership</option>
                <option value="MIN_ORDER_AMOUNT" ${type === "MIN_ORDER_AMOUNT" ? "selected" : ""}>Min Order Amount</option>
                <option value="LOCATION" ${type === "LOCATION" ? "selected" : ""}>Location (City)</option>
                <option value="PERCENTAGE" ${type === "PERCENTAGE" ? "selected" : ""}>Percentage Rollout</option>
            </select>
        </div>
        <div class="col-md-3">
            <select class="form-select form-select-sm cond-operator">
                ${allowedOps.map((op) => `<option value="${op}" ${op === selectedOp ? "selected" : ""}>${op}</option>`).join("")}
            </select>
        </div>
        <div class="col-md-4">
            <input type="text" class="form-control form-control-sm cond-value"
                   value="${escapeHtml(condition.value || "")}"
                   placeholder="${escapeHtml(PLACEHOLDER_BY_TYPE[type] || "")}" required>
        </div>
        <div class="col-md-1 d-grid">
            <button type="button" class="btn btn-sm btn-outline-danger remove-cond-btn" aria-label="Remove condition">&times;</button>
        </div>
    `;

    row.querySelector(".cond-type").addEventListener("change", (e) => {
        const nextType = e.target.value;
        const ops = OPERATORS_BY_TYPE[nextType] || ["EQUALS"];
        const opSelect = row.querySelector(".cond-operator");
        opSelect.innerHTML = ops.map((op) => `<option value="${op}">${op}</option>`).join("");
        opSelect.value = DEFAULT_OPERATOR_BY_TYPE[nextType] || ops[0];
        row.querySelector(".cond-value").placeholder = PLACEHOLDER_BY_TYPE[nextType] || "";
    });

    row.querySelector(".remove-cond-btn").addEventListener("click", () => {
        row.remove();
        updateRuleEmptyHint();
    });

    list.appendChild(row);
    updateRuleEmptyHint();
}

function openCreateFlagModal() {
    document.getElementById("flag-modal-title").textContent = "Create Feature Flag";
    document.getElementById("flag-id").value = "";
    document.getElementById("flag-form").reset();
    document.getElementById("flag-key").readOnly = false;
    document.getElementById("flag-enabled").checked = true;
    document.getElementById("rule-root-operator").value = "AND";
    document.getElementById("rule-conditions-list").innerHTML = "";
    document.getElementById("flag-form-error").classList.add("d-none");
    updateRuleEmptyHint();
    bootstrap.Modal.getOrCreateInstance(document.getElementById("flagModal")).show();
}

function openEditFlagModal(id) {
    const flag = cachedFlags.find((f) => f.id === id);
    if (!flag) return;

    document.getElementById("flag-modal-title").textContent = "Edit Feature Flag: " + flag.key;
    document.getElementById("flag-id").value = flag.id;
    document.getElementById("flag-key").value = flag.key;
    document.getElementById("flag-key").readOnly = true;
    document.getElementById("flag-name").value = flag.name;
    document.getElementById("flag-description").value = flag.description || "";
    document.getElementById("flag-enabled").checked = Boolean(flag.enabled);
    document.getElementById("flag-form-error").classList.add("d-none");

    const rc = flag.ruleConfig || { operator: "AND", conditions: [], groups: [] };
    document.getElementById("rule-root-operator").value = rc.operator || "AND";
    const list = document.getElementById("rule-conditions-list");
    list.innerHTML = "";

    const flatConditions = [...(rc.conditions || [])];
    if (rc.groups) {
        rc.groups.forEach((g) => {
            if (g.conditions) flatConditions.push(...g.conditions);
        });
    }
    flatConditions.forEach((c) => addConditionRow(c));
    updateRuleEmptyHint();

    bootstrap.Modal.getOrCreateInstance(document.getElementById("flagModal")).show();
}

async function handleFlagSubmit(event) {
    event.preventDefault();
    const errorEl = document.getElementById("flag-form-error");
    errorEl.classList.add("d-none");

    const id = document.getElementById("flag-id").value.trim();
    const conditions = Array.from(document.querySelectorAll(".rule-condition-row")).map((row) => ({
        type: row.querySelector(".cond-type").value,
        operator: row.querySelector(".cond-operator").value,
        value: row.querySelector(".cond-value").value.trim()
    }));

    const payload = {
        key: document.getElementById("flag-key").value.trim().toUpperCase(),
        name: document.getElementById("flag-name").value,
        description: document.getElementById("flag-description").value,
        enabled: document.getElementById("flag-enabled").checked,
        ruleConfig: {
            operator: document.getElementById("rule-root-operator").value,
            conditions,
            groups: []
        }
    };

    try {
        if (id) {
            await apiRequest(`/api/admin/flags/${encodeURIComponent(id)}`, {
                method: "PUT",
                body: JSON.stringify(payload)
            });
            showToast("Feature flag updated.");
        } else {
            await apiRequest("/api/admin/flags", {
                method: "POST",
                body: JSON.stringify(payload)
            });
            showToast("Feature flag created.");
        }
        bootstrap.Modal.getOrCreateInstance(document.getElementById("flagModal")).hide();
        await Promise.all([loadFeatureFlags(), loadAuditLogs()]);
    } catch (error) {
        errorEl.textContent = error.message;
        errorEl.classList.remove("d-none");
    }
}

async function handlePreviewSubmit(event) {
    event.preventDefault();
    const box = document.getElementById("preview-result-box");
    const key = document.getElementById("preview-flag-key").value;
    if (!key) return;

    try {
        const result = await apiRequest(`/api/admin/flags/${encodeURIComponent(key)}/preview`, {
            method: "POST",
            body: JSON.stringify({
                customerId: document.getElementById("preview-customer-id").value,
                membershipType: document.getElementById("preview-membership").value || null,
                orderAmount: Number(document.getElementById("preview-order-amount").value || 0),
                city: document.getElementById("preview-city").value
            })
        });

        const detailsHtml = (result.details || []).length
            ? `<ul class="small mb-0 mt-2">
                ${result.details.map((d) => `
                    <li>
                        <span class="badge ${d.matched ? "text-bg-success" : "text-bg-secondary"} me-1">
                            ${d.matched ? "MATCH" : "MISS"}
                        </span>
                        <code>${escapeHtml(d.ruleDescription)}</code>
                    </li>
                `).join("")}
               </ul>`
            : "";

        box.className = `mt-3 alert ${result.enabled ? "alert-success" : "alert-secondary"} mb-0`;
        box.innerHTML = `
            <div class="d-flex justify-content-between align-items-center">
                <strong>${escapeHtml(result.flagKey)} &rarr; ${result.enabled ? "TRUE (Enabled)" : "FALSE (Disabled)"}</strong>
            </div>
            <div class="small mt-1">${escapeHtml(result.reason)}</div>
            ${detailsHtml}
        `;
        box.classList.remove("d-none");
    } catch (error) {
        box.className = "mt-3 alert alert-danger mb-0";
        box.textContent = error.message;
        box.classList.remove("d-none");
    }
}

async function loadAuditLogs() {
    const tbody = document.getElementById("audit-logs-tbody");
    const emptyEl = document.getElementById("audit-logs-empty");
    if (!tbody) return;

    try {
        const logs = await apiRequest("/api/admin/audit-logs");
        if (!logs.length) {
            tbody.innerHTML = "";
            emptyEl.classList.remove("d-none");
            return;
        }
        emptyEl.classList.add("d-none");
        tbody.innerHTML = logs.map((entry) => `
            <tr>
                <td class="small">${escapeHtml(entry.actorUserId)}</td>
                <td><span class="badge text-bg-light border">${escapeHtml(entry.action)}</span></td>
                <td><code>${escapeHtml(entry.targetKey)}</code></td>
                <td class="small">${escapeHtml(entry.summary)}</td>
                <td class="small text-secondary">${escapeHtml(entry.timestamp ? entry.timestamp.replace("T", " ").slice(0, 19) : "")}</td>
            </tr>
        `).join("");
    } catch (error) {
        showToast("Failed to load audit logs: " + error.message, "danger");
    }
}

// ---------------- Shared Admin Bootstrap ----------------

document.addEventListener("DOMContentLoaded", async () => {
    const user = await fetchCurrentUser();
    if (!user) {
        window.location.href = `/login.html?next=${encodeURIComponent(window.location.pathname)}`;
        return;
    }

    if (user.role !== "ADMIN") {
        document.getElementById("admin-access-denied").classList.remove("d-none");
        return;
    }

    document.getElementById("admin-shell").classList.remove("d-none");
    document.getElementById("admin-user-label").textContent = user.displayName;
    document.getElementById("admin-logout-btn").addEventListener("click", logoutUser);

    if (document.getElementById("admin-products-tbody")) {
        document.getElementById("open-create-btn").addEventListener("click", openCreateModal);
        document.getElementById("product-form").addEventListener("submit", handleProductSubmit);
        document.getElementById("confirm-delete-btn").addEventListener("click", () => confirmDelete(false));
        document.getElementById("confirm-deactivate-btn").addEventListener("click", () => confirmDelete(true));
        await loadAdminProducts();
    }

    if (document.getElementById("admin-dashboard-main")) {
        await loadDashboard();
    }

    if (document.getElementById("admin-flags-main")) {
        document.getElementById("open-create-flag-btn").addEventListener("click", openCreateFlagModal);
        document.getElementById("add-condition-btn").addEventListener("click", () => addConditionRow());
        document.getElementById("flag-form").addEventListener("submit", handleFlagSubmit);
        document.getElementById("flag-preview-form").addEventListener("submit", handlePreviewSubmit);
        await Promise.all([loadFeatureFlags(), loadAuditLogs()]);
    }
});

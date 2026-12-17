const FALLBACK_PRODUCT_SVG =
    "data:image/svg+xml;utf8," +
    encodeURIComponent(
        `<svg xmlns="http://www.w3.org/2000/svg" width="600" height="450" viewBox="0 0 600 450">
            <rect width="600" height="450" fill="#eef2f6"/>
            <rect x="220" y="140" width="160" height="130" rx="12" fill="#cbd5e1"/>
            <circle cx="265" cy="185" r="16" fill="#94a3b8"/>
            <path d="M235 250l45-45 35 30 25-20 30 35z" fill="#64748b"/>
            <text x="300" y="315" text-anchor="middle" font-family="system-ui,sans-serif" font-size="18" fill="#64748b">
                ShopPilot Product
            </text>
        </svg>`
    );

/**
 * Performs a JSON fetch request and throws a descriptive Error on non-2xx responses.
 */
async function apiRequest(path, options = {}) {
    const headers = { ...(options.headers || {}) };
    if (options.body && !headers["Content-Type"]) {
        headers["Content-Type"] = "application/json";
    }

    const response = await fetch(path, {
        ...options,
        credentials: "same-origin",
        headers
    });

    const text = await response.text();
    let payload = null;
    if (text) {
        try {
            payload = JSON.parse(text);
        } catch {
            payload = { raw: text };
        }
    }

    if (!response.ok) {
        const message = (payload && payload.error) || `Request failed with status ${response.status}`;
        throw new Error(message);
    }

    return payload;
}

function formatPrice(value) {
    const numeric = Number(value);
    if (Number.isNaN(numeric)) {
        return "₹0.00";
    }
    return "₹" + numeric.toLocaleString("en-IN", {
        minimumFractionDigits: 2,
        maximumFractionDigits: 2
    });
}

function escapeHtml(value) {
    return String(value ?? "")
        .replace(/&/g, "&amp;")
        .replace(/</g, "&lt;")
        .replace(/>/g, "&gt;")
        .replace(/"/g, "&quot;")
        .replace(/'/g, "&#39;");
}

function resolveProductImage(imageUrl) {
    if (!imageUrl || !String(imageUrl).trim()) {
        return FALLBACK_PRODUCT_SVG;
    }
    return String(imageUrl).trim();
}

function showToast(message, variant = "success") {
    let container = document.getElementById("sp-toast-container");
    if (!container) {
        container = document.createElement("div");
        container.id = "sp-toast-container";
        container.className = "toast-container sp-toast-container";
        document.body.appendChild(container);
    }

    const bgClass = variant === "danger" ? "text-bg-danger" : "text-bg-success";
    const toastEl = document.createElement("div");
    toastEl.className = `toast align-items-center ${bgClass} border-0`;
    toastEl.setAttribute("role", "status");
    toastEl.setAttribute("aria-live", "polite");
    toastEl.innerHTML = `
        <div class="d-flex">
            <div class="toast-body">${escapeHtml(message)}</div>
            <button type="button" class="btn-close btn-close-white me-2 m-auto" data-bs-dismiss="toast" aria-label="Close"></button>
        </div>
    `;

    container.appendChild(toastEl);
    const toast = new bootstrap.Toast(toastEl, { delay: 3200 });
    toastEl.addEventListener("hidden.bs.toast", () => toastEl.remove());
    toast.show();
}

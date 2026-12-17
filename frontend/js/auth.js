window.shopPilotUser = null;

/**
 * Fetches the authenticated user from /api/auth/me without using localStorage.
 */
async function fetchCurrentUser() {
    try {
        return await apiRequest("/api/auth/me");
    } catch {
        return null;
    }
}

async function logoutUser() {
    try {
        await apiRequest("/api/auth/logout", { method: "POST" });
    } finally {
        window.location.href = "/login.html";
    }
}

async function refreshCartBadge() {
    const badge = document.getElementById("nav-cart-count");
    if (!badge) return;

    if (!window.shopPilotUser || window.shopPilotUser.role !== "CUSTOMER") {
        badge.textContent = "0";
        return;
    }

    try {
        const cart = await apiRequest("/api/cart");
        badge.textContent = String(cart.itemCount || 0);
    } catch {
        badge.textContent = "0";
    }
}

async function renderNavbarAuth() {
    const container = document.getElementById("navbar-auth");
    if (!container) return;

    const user = await fetchCurrentUser();
    window.shopPilotUser = user;
    document.dispatchEvent(new CustomEvent("shoppilot:auth-ready", { detail: user }));

    if (!user) {
        container.innerHTML = `
            <a href="/login.html" class="btn btn-sm btn-outline-primary">Login</a>
            <a href="/register.html" class="btn btn-sm btn-accent">Register</a>
        `;
        return;
    }

    const roleLinks = user.role === "ADMIN"
        ? `<a href="/admin/dashboard.html" class="btn btn-sm btn-outline-secondary">Admin Dashboard</a>`
        : `
            <a href="/orders.html" class="btn btn-sm btn-outline-secondary">My Orders</a>
            <a href="/cart.html" class="btn btn-sm btn-outline-primary position-relative">
                Cart <span id="nav-cart-count" class="badge text-bg-primary ms-1">0</span>
            </a>
        `;

    container.innerHTML = `
        ${roleLinks}
        <span class="small text-secondary d-none d-md-inline">
            <strong>${escapeHtml(user.displayName)}</strong>
            <span class="badge text-bg-light border ms-1">${escapeHtml(user.role)}</span>
        </span>
        <button id="logout-btn" type="button" class="btn btn-sm btn-outline-danger">Logout</button>
    `;

    document.getElementById("logout-btn").addEventListener("click", logoutUser);
    if (user.role === "CUSTOMER") {
        await refreshCartBadge();
    }
}

function initLoginPage() {
    const form = document.getElementById("login-form");
    if (!form) return;

    const params = new URLSearchParams(window.location.search);
    if (params.get("registered") === "1") {
        document.getElementById("login-registered-alert")?.classList.remove("d-none");
    }

    form.addEventListener("submit", async (event) => {
        event.preventDefault();
        const errorBox = document.getElementById("login-error");
        const submitBtn = document.getElementById("login-submit-btn");
        errorBox.classList.add("d-none");
        submitBtn.disabled = true;

        try {
            const user = await apiRequest("/api/auth/login", {
                method: "POST",
                body: JSON.stringify({
                    emailOrUserId: document.getElementById("login-id").value,
                    password: document.getElementById("login-password").value
                })
            });

            const nextUrl = params.get("next");
            if (nextUrl && nextUrl.startsWith("/")) {
                window.location.href = nextUrl;
            } else if (user.role === "ADMIN") {
                window.location.href = "/admin/dashboard.html";
            } else {
                window.location.href = "/";
            }
        } catch (error) {
            errorBox.textContent = error.message;
            errorBox.classList.remove("d-none");
        } finally {
            submitBtn.disabled = false;
        }
    });
}

function initRegisterPage() {
    const form = document.getElementById("register-form");
    if (!form) return;

    form.addEventListener("submit", async (event) => {
        event.preventDefault();
        const errorBox = document.getElementById("register-error");
        const submitBtn = document.getElementById("register-submit-btn");
        errorBox.classList.add("d-none");
        submitBtn.disabled = true;

        try {
            await apiRequest("/api/auth/register", {
                method: "POST",
                body: JSON.stringify({
                    displayName: document.getElementById("reg-name").value,
                    emailOrUserId: document.getElementById("reg-id").value,
                    password: document.getElementById("reg-password").value,
                    city: document.getElementById("reg-city").value
                })
            });
            window.location.href = "/login.html?registered=1";
        } catch (error) {
            errorBox.textContent = error.message;
            errorBox.classList.remove("d-none");
        } finally {
            submitBtn.disabled = false;
        }
    });
}

document.addEventListener("DOMContentLoaded", () => {
    renderNavbarAuth();
    initLoginPage();
    initRegisterPage();
});

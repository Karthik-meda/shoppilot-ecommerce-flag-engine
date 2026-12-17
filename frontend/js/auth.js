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

async function renderNavbarAuth() {
    const container = document.getElementById("navbar-auth");
    if (!container) return;

    const user = await fetchCurrentUser();
    if (!user) {
        container.innerHTML = `
            <a href="/login.html" class="btn btn-sm btn-outline-primary">Login</a>
            <a href="/register.html" class="btn btn-sm btn-accent">Register</a>
        `;
        return;
    }

    const adminLink = user.role === "ADMIN"
        ? `<a href="/admin/products.html" class="btn btn-sm btn-outline-secondary">Admin Panel</a>`
        : "";

    container.innerHTML = `
        ${adminLink}
        <span class="small text-secondary">
            <strong>${escapeHtml(user.displayName)}</strong>
            <span class="badge text-bg-light border ms-1">${escapeHtml(user.role)}</span>
        </span>
        <button id="logout-btn" type="button" class="btn btn-sm btn-outline-danger">Logout</button>
    `;

    document.getElementById("logout-btn").addEventListener("click", logoutUser);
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
                window.location.href = "/admin/products.html";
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

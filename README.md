# ShopPilot

**E-commerce Platform with Dynamic Feature Flag Management**

ShopPilot is a full-stack MVP combining a customer shopping experience and an administrator dashboard on a **Node.js + Express.js** REST backend written with clean ES6 OOP classes, JSON-file persistence, and a runtime feature-flag rule engine—using **only `express`** as an external dependency.

---

## Key Features

### Customer Experience
* **Registration & Authentication**: Customer sign-up (`POST /api/auth/register`), salted `scrypt` password hashing via Node's built-in `node:crypto`, `HttpOnly` + `SameSite=Lax` server-side session cookies, and persistent login across server restarts while unexpired.
* **Product Catalogue & Search**: Responsive Bootstrap 5 product grid, detail view (`/product.html?id=...`), case-insensitive partial search across name/description/category, category & price range filters, and price sorting (`price_asc`, `price_desc`).
* **Shopping Cart & Demo Checkout**: Per-customer persisted cart (`data/carts.json`), unavailable-item protection, server-side subtotal/delivery/total calculation, clearly labelled demo payment (*"Pay on demo order"* or *"Pay on Demo UPI (Beta)"* when `NEW_PAYMENT_OPTION` is enabled), and customer-scoped order history (`/orders.html`) with product name & unit price snapshots.

### Administrator Dashboard & Feature Flag Engine
* **Live Dashboard** (`/admin/dashboard.html`): Real-time product, order, and flag counts from `/api/admin/dashboard`.
* **Product Management** (`/admin/products.html`): Create, edit, activate/deactivate, and delete products (automatically marks products unavailable instead of hard-deleting when referenced in existing orders).
* **Dynamic Feature Flag Engine** (`/admin/feature-flags.html`):
  * Four pre-seeded demo flags:
    * `FREE_DELIVERY`: Enabled for eligible members (`PRIME`, `VIP`) **OR** orders `>= ₹999`.
    * `NEW_CHECKOUT_UI`: Deterministic **30%** cohort rollout using SHA-256 of `customerId + ":" + flagKey`.
    * `EXPRESS_DELIVERY`: Location targeting for customers in `Hyderabad` or `Bengaluru`.
    * `NEW_PAYMENT_OPTION`: Global kill switch controlling visibility of the beta demo payment option.
  * **Rule Builder & Kill Switch**: Create/edit flags, toggle global kill switches, combine `MEMBERSHIP`, `MIN_ORDER_AMOUNT`, `LOCATION`, and `PERCENTAGE` rules with `AND`/`OR` logic without changing backend code.
  * **Evaluation Preview & Audit History**: Test sample contexts (`POST /api/admin/flags/{key}/preview`) with clear true/false explanations, and view recorded flag changes in `data/audit-logs.json`.

---

## Architecture, OOP & Tech Stack

| Layer | Choice |
| :--- | :--- |
| Runtime | Node.js 24 (`node:crypto`, `node:fs`, `node:test`) |
| Backend Framework | Express.js (`express` — sole external dependency) |
| Frontend | HTML5, CSS3, Vanilla JavaScript, Bootstrap 5.3 |
| Persistence | JSON files under `data/` + `Map`-indexed ES6 repositories |
| Testing | Built-in `node --test` + `node:assert/strict` |

### OOP & DSA Highlights
* **Encapsulation**: `Product`, `User`, and `FeatureFlag` use private `#` fields and validated setters; `User.toProfile()` ensures `passwordHash` is never returned in API responses.
* **Inheritance & Polymorphism (Strategy Pattern)**: `MembershipRule`, `MinimumOrderRule`, `LocationRule`, and `PercentageRule` extend `TargetingRule`, instantiated dynamically by `createRule()` and evaluated by `FeatureEvaluator`.
* **Repository Inheritance & $O(1)$ Indexing**: `BaseJsonRepository` encapsulates `Map` storage and safe temp-file + rename JSON writes (`JsonStore`), extended by `ProductRepository`, `UserRepository` (with secondary login `Map`), `FeatureFlagRepository` (with secondary key `Map`), `SessionRepository`, `CartRepository`, `OrderRepository`, and `AuditLogRepository`.
* **Custom Error Hierarchy**: `ValidationError` (400), `UnauthorizedError` (401), `ForbiddenError` (403), `NotFoundError` (404), and `ConflictError` (409) extend `AppError` for centralized Express error handling.

### Folder Structure
```text
├── package.json
├── server.js                              # App wiring & Express startup
├── .gitignore
├── data/                                  # Runtime JSON files (gitignored)
├── frontend/
│   ├── index.html, product.html           # Customer catalogue & details
│   ├── login.html, register.html          # Auth pages
│   ├── cart.html, orders.html             # Cart, demo checkout & order history
│   ├── admin/
│   │   ├── dashboard.html                 # Live admin metrics
│   │   ├── products.html                  # Product CRUD table
│   │   └── feature-flags.html             # Flag CRUD, rule builder, preview, audit logs
│   ├── css/ (style.css, customer.css, admin.css)
│   └── js/  (api.js, auth.js, products.js, cart.js, orders.js, admin.js)
├── src/
│   ├── config/appConfig.js                # Port, dataDir, frontendDir, default admin
│   ├── enums/constants.js                 # Frozen role, status, and rule enums
│   ├── models/                            # Product, User, Order, FeatureFlag
│   ├── repositories/                      # BaseJsonRepository + domain repositories
│   ├── rules/                             # targetingRules.js + FeatureEvaluator.js
│   ├── services/                          # Auth, Product, Cart, Order, FeatureFlag services
│   ├── middleware/authMiddleware.js       # Cookie parsing, session & role checks
│   ├── controllers/routes.js              # Express route handlers
│   └── utils/                             # errors.js, jsonStore.js, password.js
└── tests/shoppilot.test.js                # Unit tests (node:test)
```

---

## Prerequisites & Setup

* **Node.js 20+** (verified on Node.js `v24.21.0`)

### Configuration Environment Variables (Optional)

| Variable | Default | Purpose |
| :--- | :--- | :--- |
| `SHOPPILOT_PORT` (or `PORT`) | `7070` | HTTP server listening port |
| `SHOPPILOT_DATA_DIR` | `data` | Directory where JSON files are persisted |
| `SHOPPILOT_FRONTEND_DIR` | `frontend` | Static frontend directory |
| `SHOPPILOT_ADMIN_ID` | `admin@shoppilot.local` | Seeded admin login ID |
| `SHOPPILOT_ADMIN_PASSWORD` | `Admin@123` | Seeded admin password (hashed on first startup) |
| `SHOPPILOT_SESSION_TTL_MINUTES` | `1440` | Session cookie/server lifetime in minutes (24h) |

---

## Running Locally (Windows PowerShell / VS Code)

```powershell
# Install the single dependency (express)
npm install

# Run all unit tests
npm test

# Start the server on http://localhost:7070
npm start
```

Open **`http://localhost:7070/`** in Chrome.

### Default Demo Admin Setup
On first startup (when no admin exists in `data/users.json`), ShopPilot seeds:
* **Email / User ID**: `admin@shoppilot.local`
* **Password**: `Admin@123`

Log in at `http://localhost:7070/login.html` to access `/admin/dashboard.html`, `/admin/products.html`, and `/admin/feature-flags.html`.

---

## API Overview

| Group | Method & Path | Access | Purpose |
| :--- | :--- | :--- | :--- |
| Health | `GET /health` | Public | Server status check |
| Auth | `POST /api/auth/register` | Public | Register customer account |
| Auth | `POST /api/auth/login` | Public | Authenticate & set `HttpOnly` cookie |
| Auth | `POST /api/auth/logout` | Authenticated | Invalidate session & clear cookie |
| Auth | `GET /api/auth/me` | Authenticated | Return current user profile (no hash) |
| Products | `GET /api/products` | Public | List available products (supports filters) |
| Products | `GET /api/products/search?q=...` | Public | Search, filter (`category`, `minPrice`, `maxPrice`), sort (`price_asc`, `price_desc`) |
| Products | `GET /api/products/{id}` | Public | Product details |
| Admin Products | `GET / POST /api/admin/products` | Admin | List all products / create product |
| Admin Products | `PUT / DELETE /api/admin/products/{id}` | Admin | Update / delete or deactivate product |
| Cart | `GET /api/cart` | Customer | Get cart with server-calculated totals |
| Cart | `POST /api/cart/items` | Customer | Add available product to cart |
| Cart | `PUT / DELETE /api/cart/items/{productId}` | Customer | Update quantity / remove item |
| Orders | `POST / GET /api/orders` | Customer | Place demo order / list own orders |
| Orders | `GET /api/orders/{id}` | Owner or Admin | Get permitted order details |
| Features | `GET /api/features/{key}/evaluate` | Public (trusted context) | Evaluate flag for current server session & cart |
| Admin Flags | `GET / POST /api/admin/flags` | Admin | List / create feature flags |
| Admin Flags | `PUT /api/admin/flags/{id}` | Admin | Update flag rules or kill switch |
| Admin Flags | `POST /api/admin/flags/{key}/preview` | Admin | Preview flag evaluation for sample context |
| Admin Audit | `GET /api/admin/audit-logs` | Admin | Read administrative audit history |
| Admin Summary | `GET /api/admin/dashboard` | Admin | Live product, order, and flag metrics |

---

## Known Limitations (Demo / MVP Scope)

* **JSON-file Persistence**: Data is stored locally in `data/*.json` using in-memory `Map` collections and temp-file atomic renames. Production deployments would replace this with a shared database (such as PostgreSQL), multi-instance session storage, HTTPS, and rate limiting.
* **Demo Checkout**: Checkout uses `"Pay on demo order"` (and optional `"Pay on Demo UPI (Beta)"`) with no real payment gateway or card processing.

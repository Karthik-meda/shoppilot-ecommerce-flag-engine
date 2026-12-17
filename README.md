# ShopPilot

**E-commerce Platform with Dynamic Feature Flag Management**

ShopPilot is a full-stack MVP combining a customer shopping experience and an administrator dashboard on a single **Java 21 + Javalin** backend with JSON-file persistence and a runtime feature-flag rule engine.

---

## Key Features

### Customer Experience
* **Registration & Authentication**: Customer sign-up (`POST /api/auth/register`), BCrypt password hashing, `HttpOnly` + `SameSite=Lax` server-side session cookies, and persistent login across server restarts while unexpired.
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
  * **Rule Builder & Kill Switch**: Create/edit flags, toggle global kill switches, combine `MEMBERSHIP`, `MIN_ORDER_AMOUNT`, `LOCATION`, and `PERCENTAGE` rules with `AND`/`OR` logic without changing Java code.
  * **Evaluation Preview & Audit History**: Test sample contexts (`POST /api/admin/flags/{key}/preview`) with clear true/false explanations, and view recorded flag changes in `data/audit-logs.json`.

---

## Architecture & Tech Stack

| Layer | Choice |
| :--- | :--- |
| Language | Java 21 (LTS) |
| Build Tool | Apache Maven 3.9+ |
| Web / REST | Javalin 6.3.0 + Jackson Databind 2.17.2 |
| Password Hashing | jBCrypt (`org.mindrot:jbcrypt:0.4`) |
| Frontend | HTML5, CSS3, Vanilla JavaScript, Bootstrap 5.3 |
| Persistence | JSON files under configurable `data/` directory + lock-protected Java collections |
| Testing | JUnit 5 (`junit-jupiter`) + Thunder Client / PowerShell HTTP checks |

### Folder Structure
```text
├── pom.xml
├── .gitignore
├── data/                                   # Runtime JSON files (gitignored)
├── frontend/
│   ├── index.html, product.html            # Customer catalogue & details
│   ├── login.html, register.html           # Auth pages
│   ├── cart.html, orders.html              # Cart, demo checkout & order history
│   ├── admin/
│   │   ├── dashboard.html                  # Live admin metrics
│   │   ├── products.html                   # Product CRUD table
│   │   └── feature-flags.html              # Flag CRUD, rule builder, preview, audit logs
│   ├── css/ (style.css, customer.css, admin.css)
│   └── js/  (api.js, auth.js, products.js, cart.js, orders.js, admin.js)
└── src/
    ├── main/java/com/shoppilot/
    │   ├── Main.java                       # App wiring & startup
    │   ├── config/AppConfig.java           # Env config, Jackson, error handlers
    │   ├── controller/                     # HTTP route mapping
    │   ├── enums/                          # UserRole, OrderStatus, RuleType, RuleOperator, LogicalOperator
    │   ├── middleware/AuthMiddleware.java  # Session resolution & role enforcement
    │   ├── model/                          # Domain models & RuleConfig
    │   ├── repository/                     # Repository interfaces & JSON implementations
    │   ├── rules/                          # TargetingRule strategies & FeatureEvaluator
    │   ├── service/                        # Business logic & domain exceptions
    │   └── util/                           # JsonFileStore & PasswordUtil
    └── test/java/com/shoppilot/            # JUnit 5 unit tests
```

---

## Prerequisites & Setup

* **Java 21** (`java -version` → `21.x`)
* **Apache Maven 3.9+** (`mvn -version`)

### Configuration Environment Variables (Optional)

| Variable | Default | Purpose |
| :--- | :--- | :--- |
| `SHOPPILOT_PORT` (or `PORT`) | `7070` | HTTP server listening port |
| `SHOPPILOT_DATA_DIR` | `data` | Directory where JSON files are persisted |
| `SHOPPILOT_FRONTEND_DIR` | `frontend` | Static frontend directory |
| `SHOPPILOT_ADMIN_ID` | `admin@shoppilot.local` | Seeded admin login ID |
| `SHOPPILOT_ADMIN_PASSWORD` | `Admin@123` | Seeded admin password (BCrypt-hashed on first startup) |
| `SHOPPILOT_SESSION_TTL_MINUTES` | `1440` | Session cookie/server lifetime in minutes (24h) |

---

## Running Locally (Windows PowerShell / VS Code)

```powershell
# Run all JUnit 5 unit tests
mvn test

# Start the server on default port 7070
mvn compile exec:java
```

To run on a custom port or data directory:
```powershell
$env:SHOPPILOT_PORT = "8080"
$env:SHOPPILOT_DATA_DIR = "C:\temp\shoppilot-data"
mvn compile exec:java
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

## Rule Evaluation & Security Policies

1. **Evaluation Order (`FeatureEvaluator`)**:
   * If `flag.enabled == false` (global kill switch off), evaluation **always** returns `false`.
   * If `flag.enabled == true` and `ruleConfig` has no conditions or groups, evaluation returns `true`.
   * Direct conditions and nested `RuleGroup`s are evaluated left-to-right; each group combines its conditions with its own `AND`/`OR` operator, and top-level items combine using `ruleConfig.operator`.
2. **Unauthenticated Policy**: Requests without an authenticated `CUSTOMER` session safely evaluate `MEMBERSHIP`, `LOCATION`, and `PERCENTAGE` rules to `false` rather than generating unstable cohorts.
3. **Server-Side Trust**: Cart totals, delivery fees, membership eligibility, and feature evaluations are derived strictly on the backend from the authenticated session and persisted products/cart—client-submitted totals or spoofed query attributes are ignored.
4. **Local HTTP Cookie Behaviour**: Session cookies (`SHOPPILOT_SESSION`) set `HttpOnly` and `SameSite=Lax`. The `Secure` attribute is enabled automatically when served over HTTPS (`ctx.scheme()` or `X-Forwarded-Proto: https`) and omitted on `http://localhost` so local HTTP development works in Chrome and Thunder Client.

---

## Known Limitations (Demo / MVP Scope)

* **JSON-file Persistence**: Data is stored in local JSON files (`data/*.json`) using in-memory maps and `ReentrantReadWriteLock` synchronization with temporary-file atomic replacement. This is designed for local/demo-scale usage—production deployments require a transactional shared database (such as PostgreSQL), multi-instance session storage, HTTPS termination, rate limiting, and CSRF/security hardening.
* **Demo Checkout**: Checkout uses `"Pay on demo order"` (and optional `"Pay on Demo UPI (Beta)"`) with no real payment gateway or card processing.

# ShopPilot

**E-commerce Platform with Dynamic Feature Flag Management**

ShopPilot is a full-stack web application built using **Core Java 21** for the backend and **HTML, CSS, and JavaScript** for the frontend. It demonstrates Object-Oriented Programming (OOP), Data Structures and Algorithms (DSA), REST API design, and dynamic feature flags stored in JSON files.

---

## What It Contains

### 1. Customer Storefront
* **Account Register & Login**: Customers can create an account, sign in securely using session cookies, and stay logged in across page refreshes and server restarts.
* **Product Catalogue & Search**: Displays available products in a responsive grid with product detail pages, keyword search (by name, description, or category), category and price filters, and price sorting (low-to-high and high-to-low).
* **Shopping Cart & Demo Checkout**: Customers can add available items, change quantities, remove items, view server-calculated subtotal and delivery fees, place a demo order (`Pay on demo order`), and view their own order history.

### 2. Admin Dashboard & Feature Flags
* **Dashboard Summary**: Shows live counts for total products, available products, total orders, and configured feature flags.
* **Product Management**: Admins can add, edit, activate/deactivate, or delete products. Products used in past orders are marked unavailable instead of deleted so old order records stay intact.
* **Feature Flag Engine**: Admins can create flags, toggle global on/off switches, build targeting rules (`AND` / `OR`) from the UI, preview how a flag evaluates for a sample customer, and review change logs in Audit History.
  * **Default Demo Flags**:
    * `FREE_DELIVERY` — Free delivery for eligible members (`PRIME`, `VIP`) or orders `>= ₹999`.
    * `NEW_CHECKOUT_UI` — Enabled for a consistent 30% group of customers.
    * `EXPRESS_DELIVERY` — Enabled for customers in `Hyderabad` or `Bengaluru`.
    * `NEW_PAYMENT_OPTION` — Global switch to show or hide a second demo payment option.

---

## Tech Stack

| Part | Technology |
| :--- | :--- |
| Backend | Core Java 21 (`com.sun.net.httpserver.HttpServer`) |
| Frontend | HTML5, CSS3, JavaScript |
| Data Storage | JSON files (`data/`) and Java Collections (`LinkedHashMap`, `ArrayList`) |
| Password Security | Salted password hashing (`PBKDF2WithHmacSHA256` + `SecureRandom`) |
| Testing | Core Java unit test suite (`ShopPilotTests.java`) |

---

## OOP & DSA Concepts Used

* **Encapsulation**: Model classes (`Product`, `User`, `CartItem`, `FeatureFlag`) keep fields private and check rules inside setters (such as rejecting blank names or negative prices).
* **Abstraction**: Repository interfaces (`ProductRepository`, `UserRepository`, `OrderRepository`, etc.) and the `TargetingRule` interface separate what operations exist from how they work.
* **Polymorphism**: `MembershipRule`, `MinimumOrderRule`, `LocationRule`, and `PercentageRule` all implement `TargetingRule` and are evaluated through the same `evaluate()` method.
* **Composition**: `FeatureFlag` holds a `RuleConfig` object, and `Order` holds a list of `OrderItem` snapshots.
* **DSA & Collections**:
  * `LinkedHashMap` stores records in memory for fast $O(1)$ lookup by ID, email, or flag key.
  * SHA-256 hashing modulo 100 (`% 100`) places each customer into a stable 0–99 bucket for percentage rollouts.
  * Custom JSON parser reads and writes nested JSON objects and arrays using recursion.

---

## Project Folder Structure

```text
├── .gitignore
├── README.md
├── data/                                   # Saved JSON files (created when running)
├── frontend/
│   ├── index.html, product.html            # Customer store & product details
│   ├── login.html, register.html           # Login & sign-up pages
│   ├── cart.html, orders.html              # Cart, demo checkout & order history
│   ├── admin/
│   │   ├── dashboard.html                  # Admin overview
│   │   ├── products.html                   # Product management table
│   │   └── feature-flags.html              # Feature flag builder, preview & audit log
│   ├── css/ (style.css, customer.css, admin.css)
│   └── js/  (api.js, auth.js, products.js, cart.js, orders.js, admin.js)
└── src/
    ├── main/java/com/shoppilot/
    │   ├── Main.java                       # Starts the app and connects all layers
    │   ├── config/AppConfig.java           # Reads port, folders, and admin defaults
    │   ├── http/                           # HTTP server, routes, cookies, static files
    │   ├── enums/                          # Roles, order statuses, rule operators
    │   ├── model/                          # Product, User, Order, FeatureFlag, etc.
    │   ├── repository/                     # Loads and saves JSON files
    │   ├── rules/                          # Targeting rules and flag evaluator
    │   ├── service/                        # Core business logic and error classes
    │   ├── middleware/AuthMiddleware.java  # Checks login sessions and admin/customer roles
    │   ├── controller/                     # Handles API requests and JSON responses
    │   └── util/                           # JSON parser, file writer, password hashing
    └── test/java/com/shoppilot/ShopPilotTests.java
```

---

## How to Run Locally

### Prerequisite
* **Java 21** (`java -version` and `javac -version`)

### Commands (Windows PowerShell)
```powershell
cd "c:\projects\flag management"

# 1. Compile all Java source and test files
$files = Get-ChildItem -Path src -Recurse -Filter *.java | ForEach-Object FullName
javac -encoding UTF-8 -d out $files

# 2. Run unit tests
java -cp out com.shoppilot.ShopPilotTests

# 3. Start the server on http://localhost:7070
java -cp out com.shoppilot.Main
```

Open **`http://localhost:7070/`** in your browser.

### Default Admin Login
On first startup, the app creates a default admin account:
* **Email / User ID**: `admin@shoppilot.local`
* **Password**: `Admin@123`

*(You can override defaults using environment variables: `SHOPPILOT_PORT`, `SHOPPILOT_DATA_DIR`, `SHOPPILOT_ADMIN_ID`, `SHOPPILOT_ADMIN_PASSWORD`.)*

---

## API Endpoints

| Area | Method & Path | Access | Description |
| :--- | :--- | :--- | :--- |
| Health | `GET /health` | Public | Check if server is running |
| Auth | `POST /api/auth/register` | Public | Create a customer account |
| Auth | `POST /api/auth/login` | Public | Log in and set session cookie |
| Auth | `POST /api/auth/logout` | Logged in | Log out and clear session |
| Auth | `GET /api/auth/me` | Logged in | Get current logged-in user info |
| Products | `GET /api/products` | Public | List available products |
| Products | `GET /api/products/search?q=...` | Public | Search, filter, and sort products |
| Products | `GET /api/products/{id}` | Public | Get single product details |
| Admin Products | `GET / POST /api/admin/products` | Admin | List all products / add a product |
| Admin Products | `PUT / DELETE /api/admin/products/{id}` | Admin | Update / delete or deactivate product |
| Cart | `GET /api/cart` | Customer | Get cart items and server totals |
| Cart | `POST /api/cart/items` | Customer | Add a product to cart |
| Cart | `PUT / DELETE /api/cart/items/{productId}` | Customer | Change quantity / remove item |
| Orders | `POST / GET /api/orders` | Customer | Place demo order / list own orders |
| Orders | `GET /api/orders/{id}` | Owner or Admin | View order details |
| Feature Flags | `GET /api/features/{key}/evaluate` | Public | Check if a flag is active for current user |
| Admin Flags | `GET / POST /api/admin/flags` | Admin | List / create feature flags |
| Admin Flags | `PUT /api/admin/flags/{id}` | Admin | Edit flag rules or global switch |
| Admin Flags | `POST /api/admin/flags/{key}/preview` | Admin | Test flag rules with sample inputs |
| Admin Logs | `GET /api/admin/audit-logs` | Admin | View flag change history |
| Admin Dashboard | `GET /api/admin/dashboard` | Admin | Get live store summary counts |

---

## Scope Notes

* Data is stored locally in JSON files inside `data/` for easy demo setup; a large production system would use a database such as PostgreSQL.
* Checkout is a demo flow (`Pay on demo order`) and does not process real payments or collect card details.

# Spring Tool Suite (STS) Guide: import, run, demo

How to open, run and demo the **BistroByte** microservices in **Spring Tool Suite 4** using only the backend and Postman.

## Prerequisites

- **Spring Tool Suite 4** and **JDK 21** (STS: *Window → Preferences → Java → Installed JREs* should list a Java 21).
- Internet access the first time, so Maven can download the libraries.
- PostgreSQL is optional: every service can run on the built-in H2 database instead (Step 2).

## Step 1: Import

1. **File → Import… → Maven → Existing Maven Projects → Next**.
2. **Root Directory → Browse…** and choose the backend folder: the unzipped `bistrobyte-backend` folder, or the `backend` folder inside the project.
3. STS finds the parent and the five services. Keep all six ticked:
   - `pom.xml` (bistrobyte-parent)
   - `eureka-server`, `api-gateway`, `user-service`, `menu-service`, `order-service`
4. **Finish**. Wait until the progress bar at the bottom right is done (Maven downloads the libraries the first time).

## Step 2: Database (nothing to set)

In this folder, `user-service`, `menu-service` and `order-service` use the built-in **H2** database by default
(`spring.profiles.default: h2` in each `application.yml`), so no PostgreSQL and no run-configuration changes are needed.
Users and orders are kept in memory (fresh demo data on every start); the menu is kept in a small H2 file in the temp
folder so that two menu-service copies can share it.

**PostgreSQL instead:** create `bistrobyte_user_db`, `bistrobyte_menu_db` and `bistrobyte_order_db`, then for each
service: Boot Dashboard → right-click → **Open Config** → **Spring Boot** tab → **Profile** `postgres` → **Apply**.
Add `DB_USERNAME` / `DB_PASSWORD` in the **Environment** tab if your login differs from `application.yml`.

## Step 3: Start the services (in this order)

In the **Boot Dashboard**, select a service and press **(Re)start**:

| # | Service | Port | Main class | Wait for |
|---|---|---|---|---|
| 1 | eureka-server | 8761 | `com.bistrobyte.eureka.EurekaServerApplication` | http://localhost:8761 opens |
| 2 | user-service | 8081 | `com.bistrobyte.user.UserServiceApplication` | `Started UserServiceApplication` |
| 3 | menu-service | 8082 | `com.bistrobyte.menu.MenuServiceApplication` | `Started MenuServiceApplication` |
| 3b | menu-service-copy-8092 (optional, Step 4) | 8092 | same class | `Started MenuServiceApplication` |
| 4 | order-service | 8083 | `com.bistrobyte.order.OrderServiceApplication` | `Started OrderServiceApplication` |
| 5 | api-gateway | 8080 | `com.bistrobyte.gateway.ApiGatewayApplication` | `Started ApiGatewayApplication` |

Then wait about 30 seconds and refresh http://localhost:8761: all four services must be listed.
Every request from Postman goes to the gateway at **http://localhost:8080**.

## Step 4: Second menu-service (for the load-balancing demo)

The folder includes a ready-made launch configuration, **menu-service-copy-8092**
(`menu-service/menu-service-copy-8092.launch`): same service, port `8092`, sharing one database with the first copy
(whichever copy starts first loads the starter menu; start them one after the other, not at the same moment).

1. If you imported before this file existed: select all projects in the Package Explorer → right-click → **Refresh**.
2. Start it after the first menu-service: in the Boot Dashboard click the arrow next to **menu-service** and start
   **menu-service-copy-8092**, or use **Run → Run Configurations… → Spring Boot App → menu-service-copy-8092 → Run**.
3. About 10 seconds later Eureka lists **MENU-SERVICE** twice: `menu-service:8082` and `menu-service:8092`.

## Step 5: Postman

Import `BistroByte_Review2.postman_collection.json` (in this folder). Run folder **1 · Auth & JWT** first: it logs in
every role and saves the tokens. Then:

| Folder | Shows | Rubric |
|---|---|---|
| 1 · Auth & JWT | Login returns a JWT; sign-up can't choose a role | JWT |
| 2 · Security checks | 9 requests that are correctly refused (401 / 403 / 429) | JWT |
| 3 · CRUD · Users | Create, read, update, delete accounts (admin) | CRUD |
| 4 · CRUD · Menu | Create, read, update, sold out, delete dishes | CRUD |
| 5 · CRUD · Orders | Create, read, status update, cancel rule, delete | CRUD + microservices (Feign) |
| 6 · Load balancing | `X-Served-By` alternates between 8082 and 8092 (see **View → Show Postman Console**) | Load balancing |

Failover demo: stop the second menu-service in the Boot Dashboard, run folder 6 again: everything still passes, all on 8082.

The older `BistroByte_API_Requests.http` and `BistroByte_Postman_Collection.json` predate JWT on every service; use the Review 2 collection.

## Step 6: Tests

Right-click a service's `src/test/java` → **Run As → JUnit Test**, or right-click the parent `bistrobyte-parent`
→ **Run As → Maven test**. 29 tests cover roles (401/403), ownership, tampered and expired tokens, the login lockout and CRUD.

## Pre-seeded users

| Username | Password | Role |
|---|---|---|
| `admin` | `admin123` | ROLE_ADMIN: everything, including deletes and accounts |
| `staff` | `staff123` | ROLE_STAFF: orders, dishes, users list |
| `kitchen` | `kitchen123` | ROLE_KITCHEN: order status, sold out |
| `customer` | `customer123` | ROLE_CUSTOMER: own orders and profile only |

## Troubleshooting

| Symptom | Fix |
|---|---|
| Postman gets 503 from the gateway | The service hasn't registered with Eureka yet: wait 30 s and resend. |
| 401 on every request | Tokens missing or older than 24 h: run folder 1 again. |
| "Port … already in use" | A copy is still running: stop it in the Boot Dashboard (or quit the old STS/VS Code run). |
| 429 "Too many failed login attempts" | The lockout works: wait 5 minutes or restart user-service. |
| Red errors after import | *Right-click bistrobyte-parent → Maven → Update Project… → select all → OK*. |

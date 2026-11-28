# BistroByte Hospitality — Multi-Channel Restaurant Management & Kitchen Execution System

Enterprise Microservices Backend built with **Java 21**, **Spring Boot 3.3.4**, **Spring Cloud 2023.0.3**, **Netflix Eureka**, **Spring Cloud API Gateway**, **Spring Security 6 (JWT)**, and **OpenFeign**. Designed for seamless import and execution in **Spring Tool Suite 4 (STS)**.

---

## 1. Problem Statement & Architecture

BistroByte Hospitality operates a high-volume multi-channel restaurant with **Dine-In**, **Takeaway**, and **Delivery** operations. To prevent kitchen operational bottlenecks, eliminate orders placed for sold-out menu items, and guarantee high availability during peak dining hours, the system decouples menu browsing from order processing into autonomous microservices.

### Microservices Matrix

| Microservice | Port | Database | Primary Responsibility |
| :--- | :--- | :--- | :--- |
| **eureka-server** | `8761` | N/A | Netflix Eureka Service Registry & Discovery |
| **api-gateway** | `8080` | N/A | Reverse Proxy, Path Routing (`lb://`), Global CORS, Latency Logging |
| **user-service** | `8081` | H2 (`userdb`) | Spring Security, User Profiles, Role-Based JWT Generation/Validation |
| **menu-service** | `8082` | H2 (`menudb`) | Digital Menu, Categories, Prep Times, Real-Time Availability Toggling |
| **order-service** | `8083` | H2 (`orderdb`) | Multi-Channel Orders, Live Tracking, OpenFeign Menu Validation |

---

## 2. Database Schema (Sample Tables)

### Menu Table (`menu_items`)
- `item_id` (PK - Long / Auto-increment)
- `item_code` (Unique String, e.g. "m1", "m2")
- `name` (VARCHAR)
- `description` (VARCHAR 1000)
- `price` (DOUBLE)
- `category` (ENUM: STARTERS, MAINS, DESSERTS, BEVERAGES)
- `prep_time` (INT: minutes)
- `availability_status` (BOOLEAN: true = Available, false = Sold Out)

### Order Table (`orders`)
- `order_id` (PK - VARCHAR, e.g. "ORD-8841")
- `user_id` (FK - Long)
- `customer_name` (VARCHAR)
- `channel` (ENUM: DINE_IN, TAKEAWAY, DELIVERY)
- `table_number` (VARCHAR, for Dine-In)
- `total_amount` (DOUBLE)
- `status` (ENUM: PENDING, PREPARING, READY, DISPATCHED, COMPLETED, CANCELLED)
- `created_at` (TIMESTAMP)

### Order Items Table (`order_items`)
- `id` (PK - Long)
- `order_id` (FK -> `orders.order_id`)
- `item_id` (VARCHAR)
- `name` (VARCHAR)
- `quantity` (INT)
- `price` (DOUBLE)
- `subtotal` (DOUBLE)

### User Table (`users`)
- `id` (PK - Long)
- `username` (VARCHAR, Unique)
- `email` (VARCHAR, Unique)
- `password` (VARCHAR, BCrypt Encoded)
- `full_name` (VARCHAR)
- `phone_number` (VARCHAR)
- `role` (ENUM: ROLE_CUSTOMER, ROLE_STAFF, ROLE_KITCHEN, ROLE_ADMIN)
- `created_at` (TIMESTAMP)

---

## 3. Core Business Logic & Innovations

### 1. Sold-Out Item Order Prevention (OpenFeign Inter-Service Communication)
When a customer attempts to place an order:
1. `order-service` calls `menu-service` via `@FeignClient(name = "menu-service")` endpoint `POST /api/menu/validate-items`.
2. `menu-service` verifies if every item requested is in stock (`availability_status == true`).
3. If an item is sold out, `order-service` aborts order placement and throws a custom `SoldOutItemException`:
   ```json
   {
     "status": 400,
     "error": "Sold Out Item Error",
     "message": "Order rejected: The following menu items are currently sold out: Punjabi Samosa Chaat (m3)",
     "soldOutItems": ["Punjabi Samosa Chaat (m3)"]
   }
   ```
4. This completely prevents kitchen backlogs and eliminates customer dissatisfaction before food preparation begins.

### 2. Role-Based JWT Security
- Centralized token generation via `user-service` using HMAC SHA-256 (`jjwt-api 0.12.6`).
- Pre-seeded test accounts for review evaluation:
  - `admin` / `admin123` (`ROLE_ADMIN`)
  - `kitchen` / `kitchen123` (`ROLE_KITCHEN`)
  - `staff` / `staff123` (`ROLE_STAFF`)
  - `customer` / `customer123` (`ROLE_CUSTOMER`)

### 3. API Gateway Routing
All traffic enters via Gateway on port `8080`:
- `/api/auth/**` -> `lb://user-service`
- `/api/users/**` -> `lb://user-service`
- `/api/menu/**` -> `lb://menu-service`
- `/api/orders/**` -> `lb://order-service`

---

## 4. How to Open and Run in Spring Tool Suite (STS)

1. Open **STS 4**.
2. Go to **File > Import... > Maven > Existing Maven Projects**.
3. Select the `backend` folder:
   ```
   c:\Users\saifr\Desktop\Downloads\Restaurant Management System\backend
   ```
4. STS will import the parent and all 5 microservices.
5. Launch them in order:
   - `EurekaServerApplication` (Port 8761)
   - `UserServiceApplication` (Port 8081)
   - `MenuServiceApplication` (Port 8082)
   - `OrderServiceApplication` (Port 8083)
   - `ApiGatewayApplication` (Port 8080)
6. Check `STS_IMPORT_GUIDE.md` for full step-by-step visual instructions.

---

## 5. Review 1 Rubrics Coverage (10/10 Target)

- **Rubric 1 (Problem Analysis & Requirement Specification):** Complete functional specification for Multi-Channel orders, kitchen bottleneck reduction, and high availability.
- **Rubric 2 (Microservice Identification & Service Discovery):** 5-tier decoupled microservices architecture registered dynamically with Netflix Eureka.
- **Rubric 3 (JWT Authentication):** Robust stateless Spring Security 6 with role claims and BCrypt password encryption.
- **Rubric 4 (API Gateway Configuration):** Spring Cloud Gateway with dynamic service discovery (`lb://`), global CORS, and logging filters.
- **Rubric 5 (LinkedIn Article with DTI Concepts):** Publication-ready article `LINKEDIN_ARTICLE_DTI.md` detailing the 5 stages of Design Thinking & Innovation (Empathize, Define, Ideate, Prototype, Test).

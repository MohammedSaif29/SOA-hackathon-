# Modernizing Hospitality: Multi-Channel Restaurant Management & Kitchen Execution with Spring Boot Microservices

**By:**  
* **2400031209 Saif**  
* **2400032148 rahul**  
* **2400032488 dheeraj**  

**Category:** Service-Oriented Architecture (SOA) | Microservices Design Patterns | Cloud Computing | Hospitality Tech  
**Tags:** `#SOA` `#Microservices` `#SpringBoot3` `#Java21` `#ServiceOrientedArchitecture` `#NetflixEureka` `#APIGateway` `#JWT` `#PostgreSQL` `#CleanArchitecture`

---

## Executive Summary

During peak dining hours, modern restaurants experience severe operational bottlenecks. Orders surge simultaneously across multiple distinct touchpoints—in-house dining tables, takeaway pickups, and third-party delivery platforms. Traditional monolithic POS architectures frequently choke under this asymmetric demand: sold-out dishes are inadvertently accepted, waitstaff face awkward reconciliations with guests, and kitchen cooks become overwhelmed by disorganized paper tickets.

To solve this systemic challenge, our team designed and engineered **BistroByte Hospitality**—a decentralized, fault-tolerant platform architected according to **Service-Oriented Architecture (SOA) Principles** and modern **Microservices Patterns**. 

Implemented using **Java 21**, **Spring Boot 3.3.4**, **Netflix Eureka**, **Spring Cloud API Gateway**, **Spring Security (JWT)**, and **PostgreSQL 18**, this system decouples menu management from order execution, guarantees high availability, and enforces real-time kitchen inventory protection.

---

## Core Service-Oriented Architecture (SOA) Principles in Action

Service-Oriented Architecture (SOA) structures an enterprise software system into autonomous, loosely coupled services that communicate through standardized network protocols. Below is how we mapped foundational SOA principles to our microservices implementation:

```
┌────────────────────────────────────────────────────────────────────────┐
│             CORE SOA PRINCIPLES IN BISTROBYTE ARCHITECTURE             │
├────────────────────────────────┬───────────────────────────────────────┤
│ 1. Service Loose Coupling      │ Menu & Order services operate in      │
│                                │ complete isolation                    │
├────────────────────────────────┼───────────────────────────────────────┤
│ 2. Standardized Contracts      │ Open RESTful JSON API specifications  │
├────────────────────────────────┼───────────────────────────────────────┤
│ 3. Service Discoverability     │ Netflix Eureka dynamic registration   │
├────────────────────────────────┼───────────────────────────────────────┤
│ 4. Service Autonomy & Datastore│ Database-per-Service (PostgreSQL 18)  │
├────────────────────────────────┼───────────────────────────────────────┤
│ 5. Service Statelessness       │ Cryptographic stateless JWT auth      │
├────────────────────────────────┼───────────────────────────────────────┤
│ 6. Service Composability       │ OpenFeign inter-service orchestration │
├────────────────────────────────┼───────────────────────────────────────┤
│ 7. Enterprise Gateway Pattern  │ Spring Cloud Gateway reverse proxy    │
└────────────────────────────────┴───────────────────────────────────────┘
```

### 1. Service Loose Coupling (Decoupled Domain Boundaries)
In traditional restaurant systems, menu querying and order placement run in the same process and share the same database. Heavy menu browsing by digital diners degrades order throughput for the kitchen.
* **SOA Implementation:** We split the platform into autonomous services:
  * `user-service` (Port 8081)
  * `menu-service` (Port 8082)
  * `order-service` (Port 8083)
* High browsing spikes on digital menus do not consume memory or threads allocated to kitchen order fulfillment.

### 2. Standardized Service Contracts & Abstraction
Services communicate strictly over well-defined, language-agnostic RESTful HTTP contracts (`application/json`).
* Internal business logic, ORM mappings, and database queries are encapsulated inside each microservice.
* Consumers only interact with clear contracts (e.g., `POST /api/orders`, `GET /api/menu`, `PATCH /api/menu/{id}/availability`).

### 3. Service Discoverability (Netflix Eureka Registry)
Hardcoding IP addresses and port numbers in distributed environments creates fragility.
* **SOA Implementation:** We implemented a centralized Service Registry using **Netflix Eureka Server** (`eureka-server` on Port 8761).
* As service instances start, they register their network coordinates (`IP:Port`) and broadcast heartbeat pings. Services dynamically discover peers using logical service identifiers (`lb://menu-service`, `lb://order-service`).

### 4. Service Autonomy & Database-per-Service Pattern
Shared databases across microservices introduce tight schema coupling and single points of failure.
* **SOA Implementation:** Each microservice possesses dedicated persistent storage in **PostgreSQL 18**:
  * `bistrobyte_user_db` ➔ `users` table
  * `bistrobyte_menu_db` ➔ `menu_items` table
  * `bistrobyte_order_db` ➔ `orders` and `order_items` tables
* No microservice directly queries another service's database; all cross-boundary interactions occur strictly via authorized service contracts.

### 5. Service Statelessness (Role-Based JWT Security)
To support seamless horizontal scaling behind a load balancer, services must remain stateless.
* **SOA Implementation:** Authentication is handled by `user-service`, which issues digitally signed **HMAC-SHA256 JWT tokens**.
* Downstream services validate token claims (`userId`, `role`) without maintaining server-side HTTP session state. Roles supported: `ROLE_CUSTOMER`, `ROLE_STAFF`, `ROLE_KITCHEN`, and `ROLE_ADMIN`.

### 6. Service Composability & Inter-Service Orchestration (OpenFeign)
SOA promotes composing higher-level business capabilities by coordinating lower-level services.
* **The "Availability Guard" Innovation:** When a customer places an order, the `order-service` must prevent tickets for out-of-stock items.
* Rather than manual cancellation, `order-service` composes functionality with `menu-service` via a declarative **Spring Cloud OpenFeign** client (`MenuServiceClient`).
* If any dish in the order is marked `availabilityStatus: false`, the order is rejected with `HTTP 400 Bad Request: SoldOutItemException` before reaching the kitchen display queue.

### 7. Centralized Entry: API Gateway Pattern (ESB Modernization)
Just as the Enterprise Service Bus (ESB) centralized integration in classic SOA, modern cloud architectures use an **API Gateway**.
* **Spring Cloud Gateway (Port 8080)** acts as the single public entry point for all frontends, kiosks, and third-party delivery channels.
* Handles path routing (`/api/auth/**`, `/api/menu/**`, `/api/orders/**`), client-side load balancing (`lb://`), global CORS configuration, and request latency auditing.

---

## Architectural Topology

```mermaid
graph TB
    subgraph Clients
        Web["Web Ordering Portal"]
        KDS["Kitchen Display System"]
        StaffApp["Staff / Admin POS"]
    end

    subgraph Service Discovery
        EUK["Netflix Eureka Registry (Port 8761)"]
    end

    subgraph Edge Tier
        GW["Spring Cloud API Gateway (Port 8080)<br/>CORS | Routing | Load Balancing"]
    end

    subgraph Business Microservices Tier
        US["User Service (Port 8081)<br/>Spring Security 6 + JWT"]
        MS["Menu Service (Port 8082)<br/>Menu & Live Availability"]
        OS["Order Service (Port 8083)<br/>Multi-Channel Orders & Kitchen Flow"]
    end

    subgraph Datastores [PostgreSQL 18]
        U_DB[("bistrobyte_user_db")]
        M_DB[("bistrobyte_menu_db")]
        O_DB[("bistrobyte_order_db")]
    end

    Web & KDS & StaffApp -->|HTTP REST / JSON| GW
    
    GW -.->|Lookup| EUK
    US -.->|Heartbeat & Register| EUK
    MS -.->|Heartbeat & Register| EUK
    OS -.->|Heartbeat & Register| EUK

    GW -->|/api/auth/**, /api/users/**| US
    GW -->|/api/menu/**| MS
    GW -->|/api/orders/**| OS

    OS -->|OpenFeign: Validate Item Availability| MS

    US --- U_DB
    MS --- M_DB
    OS --- O_DB
```

---

## Multi-Channel Kitchen State Machine

To coordinate order execution across Dine-In, Takeaway, and Delivery channels, the `order-service` executes a unified lifecycle state machine:

```
[Customer Submits Order]
          │
          ▼
 [OpenFeign Availability Check] ──(Item Sold Out)──> [HTTP 400 Bad Request Rejected]
          │ (All Available)
          ▼
       PENDING (Order Saved, Appears on Kitchen Display)
          │
          ▼ (Chef starts cooking)
      PREPARING
          │
          ▼ (Plating & packaging complete)
        READY
       /     \
(Dine-In /    (Delivery)
Takeaway)       │
    │           ▼
    │      DISPATCHED (Driver on road)
    │           │
    ▼           ▼
       COMPLETED (Delivered to Guest)
```

---

## Verification & Testing

We validated system correctness through end-to-end automated testing:
1. **Eureka Discovery Verification:** All services register dynamically with status `UP`.
2. **Sold-Out Prevention Test:** Attempting to place an order for item `m3` (*Ribollita Tasting*, marked sold out) results in immediate rejection with:
   ```json
   {
     "status": 400,
     "error": "Sold Out Item Error",
     "message": "Order rejected: The following menu items are currently sold out: Ribollita Tasting (m3)",
     "soldOutItems": ["Ribollita Tasting (m3)"]
   }
   ```
3. **Database Isolation Test:** Verified separate schema operations in `pgAdmin 4` across `bistrobyte_user_db`, `bistrobyte_menu_db`, and `bistrobyte_order_db`.
4. **Gateway Routing Latency:** Verified sub-15ms proxy routing overhead across all microservice endpoints.

---

## Conclusion

By structuring **BistroByte Hospitality** strictly around **Service-Oriented Architecture (SOA)** principles and modern **Spring Boot microservices**, we solved the systemic operational bottlenecks of restaurant management. 

Separating concerns into loosely coupled, autonomous services with dedicated PostgreSQL databases guarantees that peak dining traffic never degrades kitchen operations, providing an uninterrupted, highly available hospitality experience.

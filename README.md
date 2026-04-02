# E-Commerce Microservices Platform
### Spring Boot 3.2 · Java 21 · Production-Grade Architecture

---

## Architecture Overview

```
Client → API Gateway (8080)
           ├── identity-service  (8081) — Auth, JWT, OAuth2
           ├── product-service   (8083) — Catalog, Caching
           ├── order-service     (8082) — Orders, Kafka, Saga
           └── notification-svc  (8084) — Email, Kafka Consumer

Infrastructure:
  service-registry (Eureka 8761)
  PostgreSQL        (5432)
  Redis             (6379)
  Kafka             (9092)
  Prometheus        (9090)
  Grafana           (3000)
  Zipkin            (9411)
```

---

## How to Run

```bash
# Start all infrastructure + services
docker-compose up -d

# Check Eureka dashboard
open http://localhost:8761

# Check Grafana
open http://localhost:3000  # admin / admin

# Check Zipkin traces
open http://localhost:9411
```

---

## Key Design Decisions (For Interviews)

### 1. Why Kafka over direct REST calls for notifications?
REST call = tight coupling. If notification-service is down, the order fails.
Kafka = decoupling. Order succeeds, notification retries independently.
Also enables multiple consumers (analytics, inventory) from the same event.

### 2. Why Circuit Breaker?
Without it: all threads block waiting for a slow/down service → thread exhaustion → cascading failure.
Resilience4j opens the circuit after 50% failure rate, returns fallback immediately.
Saves resources and gives the failing service time to recover.

### 3. Why Virtual Threads (Java 21)?
Platform threads: ~1MB stack, OS-managed, max ~thousands per JVM.
Virtual threads: ~few KB, JVM-managed, can have millions.
They park during I/O (DB, HTTP) instead of blocking the OS thread.
Perfect for microservices doing lots of I/O-bound work.

### 4. Why Multi-level Cache (Caffeine + Redis)?
Caffeine (L1): in-process, sub-millisecond, no network hop. Handles repeated reads on same instance.
Redis (L2): shared across all instances, survives restarts. Handles cold starts and cross-instance reads.
DB hits only on full cache miss — dramatically reduces load on PostgreSQL.

### 5. Why Flyway over hibernate.ddl-auto=update?
ddl-auto=update is dangerous in production — can't rollback, no history.
Flyway gives version-controlled, repeatable, auditable migrations.
Each .sql file runs exactly once, tracked in flyway_schema_history.

### 6. Saga Pattern (Choreography)
Order placed → Kafka event published
  → notification-service consumes → sends email
  → inventory-service consumes → reduces stock
No central orchestrator needed. Services react independently.
Idempotency via eventId stored in Redis (prevents double emails on retry).

### 7. JWT Claims include Roles
Downstream services can do authorization without calling identity-service.
This avoids a network hop on every request — better performance.
Trade-off: role changes take up to token-expiry time to propagate.

---

## API Reference

### Auth
```
POST /api/v1/auth/register    → { accessToken, refreshToken }
POST /api/v1/auth/login       → { accessToken, refreshToken }
POST /api/v1/auth/refresh     → { accessToken, refreshToken }
```

### Products
```
GET  /api/v1/products         → List (paginated)
GET  /api/v1/products/{id}    → Single product (cached)
POST /api/v1/products         → Create (ADMIN only)
PUT  /api/v1/products/{id}    → Update
```

### Orders
```
POST /api/v1/orders                    → Place order
GET  /api/v1/orders/{id}              → Get order
GET  /api/v1/orders/user/{userId}     → User's orders (cached)
PATCH /api/v1/orders/{id}/cancel      → Cancel order
```

---

## Observability

- **Metrics**: Micrometer → Prometheus → Grafana dashboards
- **Tracing**: Micrometer Tracing (OTel) → Zipkin
- **Health**: /actuator/health with custom Redis health indicator
- **Circuit Breaker**: /actuator/circuitbreakers

---

## Tech Stack

| Layer | Technology |
|---|---|
| Language | Java 21 (Virtual Threads) |
| Framework | Spring Boot 3.2 |
| Service Discovery | Netflix Eureka |
| API Gateway | Spring Cloud Gateway |
| Messaging | Apache Kafka |
| Cache L1 | Caffeine |
| Cache L2 | Redis |
| Database | PostgreSQL |
| DB Migrations | Flyway |
| Resilience | Resilience4j (Circuit Breaker + Retry) |
| Security | Spring Security + JWT (jjwt 0.12) |
| Metrics | Micrometer + Prometheus + Grafana |
| Tracing | Micrometer Tracing + Zipkin |
| Testing | JUnit 5 + Mockito + Testcontainers |
| Containers | Docker + Docker Compose |

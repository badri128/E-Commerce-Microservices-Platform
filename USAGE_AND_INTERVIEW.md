# E-Commerce Microservices — Usage Guide & Interview Prep

**Stack:** Spring Boot 3.2 · Java 21 · Kafka · Redis · PostgreSQL · Docker

---

## How to Start the Application

```bash
cd ecommerce-microservices
docker compose up -d
```

Check all containers are running:
```bash
docker compose ps
```

---

## Service URLs

| Service | URL | Purpose |
|---|---|---|
| Eureka Dashboard | http://localhost:8761 | See all registered services |
| API Gateway | http://localhost:8080 | Single entry point |
| Identity Service | http://localhost:8081 | Auth APIs |
| Order Service | http://localhost:8082 | Order APIs |
| Product Service | http://localhost:8083 | Product APIs |
| Notification Service | http://localhost:8084 | Email consumer |
| Grafana | http://localhost:3000 | Metrics dashboards (admin/admin) |
| Prometheus | http://localhost:9090 | Raw metrics |
| Zipkin | http://localhost:9411 | Distributed tracing |

---

## API Usage — Step by Step

### Step 1 — Register a User

**POST** `http://localhost:8081/api/v1/auth/register`

```json
{
  "email": "badri@test.com",
  "password": "password123",
  "firstName": "Badri",
  "lastName": "S"
}
```

**Response:**
```json
{
  "accessToken": "eyJhbGci...",
  "refreshToken": "eyJhbGci...",
  "tokenType": "Bearer",
  "expiresIn": 86400000,
  "user": {
    "id": "uuid",
    "email": "badri@test.com",
    "firstName": "Badri",
    "roles": ["USER"]
  }
}
```

---

### Step 2 — Login

**POST** `http://localhost:8081/api/v1/auth/login`

```json
{
  "email": "badri@test.com",
  "password": "password123"
}
```

Copy the `accessToken` from response — use it in all subsequent requests as:
```
Authorization: Bearer <accessToken>
```

---

### Step 3 — Refresh Token

**POST** `http://localhost:8081/api/v1/auth/refresh`

```json
{
  "refreshToken": "eyJhbGci..."
}
```

---

### Step 4 — Browse Products

**GET** `http://localhost:8083/api/v1/products`

Returns paginated list of products. Sample response:
```json
{
  "content": [
    {
      "id": "prod-001",
      "name": "MacBook Pro 14\"",
      "price": 199999.00,
      "stock": 50,
      "category": "Electronics"
    }
  ],
  "totalElements": 3,
  "totalPages": 1
}
```

**GET** `http://localhost:8083/api/v1/products/{id}`

Get a single product by ID.

---

### Step 5 — Create a Product (add via SQL or API)

**POST** `http://localhost:8083/api/v1/products`

```json
{
  "name": "iPhone 15",
  "description": "Apple iPhone 15 128GB",
  "price": 79999.00,
  "stock": 100,
  "category": "Electronics"
}
```

---

### Step 6 — Place an Order

**POST** `http://localhost:8082/api/v1/orders`

Header: `Authorization: Bearer <accessToken>`

```json
{
  "userId": "your-user-id",
  "userEmail": "badri@test.com",
  "items": [
    {
      "productId": "prod-001",
      "quantity": 1
    },
    {
      "productId": "prod-002",
      "quantity": 2
    }
  ]
}
```

**What happens behind the scenes:**
1. Order service calls product service via WebClient to validate products
2. Calculates total amount
3. Saves order to PostgreSQL
4. Publishes `OrderPlacedEvent` to Kafka topic `order.placed`
5. Notification service consumes the event and sends email
6. Status updated to `CONFIRMED`

---

### Step 7 — Get Orders

**GET** `http://localhost:8082/api/v1/orders/{orderId}`

**GET** `http://localhost:8082/api/v1/orders/user/{userId}`

---

### Step 8 — Cancel an Order

**PATCH** `http://localhost:8082/api/v1/orders/{orderId}/cancel?userId={userId}`

Only works if status is `PENDING` or `CONFIRMED`. Returns error if `SHIPPED` or `DELIVERED`.

---

### Step 9 — View Metrics in Grafana

1. Open http://localhost:3000 (admin / admin)
2. Add Prometheus data source: `http://prometheus:9090`
3. Create dashboard — search metrics like:
   - `http_server_requests_seconds_count` — request count
   - `jvm_memory_used_bytes` — memory usage
   - `resilience4j_circuitbreaker_state` — circuit breaker status

---

### Step 10 — View Distributed Traces in Zipkin

1. Open http://localhost:9411
2. Click "Run Query"
3. See full request traces across services

---

## All Methods — What They Do

### Identity Service

| Method | Endpoint | What it does |
|---|---|---|
| `POST /auth/register` | `AuthController.register()` | Validates email uniqueness, hashes password with BCrypt, saves user, returns JWT |
| `POST /auth/login` | `AuthController.login()` | Authenticates via AuthenticationManager, generates access + refresh token |
| `POST /auth/refresh` | `AuthController.refresh()` | Validates refresh token, issues new access token |
| `GET /auth/me` | `AuthController.getCurrentUser()` | Returns current authenticated user (requires JWT) |

**Key classes:**
- `JwtService.generateToken()` — builds JWT with HMAC-SHA256, embeds roles in claims
- `JwtService.isTokenValid()` — checks signature + expiry
- `JwtAuthenticationFilter.doFilterInternal()` — extracts Bearer token, populates SecurityContext on every request
- `SecurityConfig` — configures STATELESS session, registers JWT filter, enables `@PreAuthorize`

---

### Product Service

| Method | Endpoint | What it does |
|---|---|---|
| `GET /products` | `ProductController.getAllProducts()` | Returns paginated product list |
| `GET /products/{id}` | `ProductController.getProduct()` | Returns single product — checks Caffeine L1 cache, then Redis L2, then DB |
| `POST /products` | `ProductController.createProduct()` | Creates product, updates cache with `@CachePut` |
| `PUT /products/{id}` | `ProductController.updateProduct()` | Updates product, refreshes cache |
| `DELETE /products/{id}` | `ProductController.deleteProduct()` | Deletes product, evicts cache with `@CacheEvict` |

**Key classes:**
- `ProductService.getProductById()` — `@Cacheable` annotation checks cache before hitting DB
- `ProductService.checkAndReduceStock()` — bypasses cache entirely, always hits DB to prevent overselling
- `RedisCacheHealthIndicator.health()` — custom Actuator health check, pings Redis, feeds into `/actuator/health`

---

### Order Service

| Method | Endpoint | What it does |
|---|---|---|
| `POST /orders` | `OrderController.placeOrder()` | Full order flow — validate products, calculate total, save, publish Kafka event |
| `GET /orders/{id}` | `OrderController.getOrder()` | Returns order by ID (cached) |
| `GET /orders/user/{userId}` | `OrderController.getUserOrders()` | Returns all orders for user (cached) |
| `PATCH /orders/{id}/cancel` | `OrderController.cancelOrder()` | Cancels order if not shipped/delivered |

**Key classes:**
- `OrderService.placeOrder()` — orchestrates full order flow with `@Transactional`
- `OrderService.fetchProductsWithCircuitBreaker()` — `@CircuitBreaker` opens after 50% failures, calls fallback
- `OrderService.publishOrderPlacedEvent()` — sends `OrderPlacedEvent` to Kafka with idempotency UUID
- `OrderService.cancelOrder()` — validates ownership and status before cancelling
- `GlobalExceptionHandler` — catches all exceptions, returns RFC 7807 `ProblemDetail` responses
- `KafkaConfig` — configures producer with `acks=all` and `enable.idempotence=true`
- `WebClientConfig` — creates `@LoadBalanced` WebClient that resolves service names via Eureka

---

### Notification Service

| Method | What it does |
|---|---|
| `OrderEventConsumer.handleOrderPlaced()` | Listens to `order.placed` Kafka topic, checks idempotency, calls notification service |
| `NotificationService.sendOrderConfirmation()` | Builds email body, sends via JavaMailSender |
| `NotificationService.isAlreadyProcessed()` | Checks Redis for `notification:processed:{eventId}` key |
| `NotificationService.markProcessed()` | Stores eventId in Redis with 24h TTL to prevent duplicate emails |

---

### API Gateway

| What it does |
|---|
| Routes `/api/v1/auth/**` → identity-service |
| Routes `/api/v1/products/**` → product-service (with rate limiting) |
| Routes `/api/v1/orders/**` → order-service (with circuit breaker) |
| Redis-based rate limiter: 10 req/sec, burst of 20 per user/IP |
| `@LoadBalanced` routing via Eureka service names |

---

## Kafka Topics

| Topic | Producer | Consumer | Payload |
|---|---|---|---|
| `order.placed` | order-service | notification-service | `OrderPlacedEvent` (orderId, userId, items, totalAmount, eventId) |

---

## Database Schema

### identitydb
- `users` — id, email, password, first_name, last_name, enabled, created_at
- `user_roles` — user_id, roles (USER/ADMIN/MODERATOR)

### productdb
- `products` — id, name, description, price, stock, category, created_at

### orderdb
- `orders` — id, user_id, status, total_amount, created_at
- `order_items` — id, order_id, product_id, product_name, quantity, unit_price, subtotal

---

## Interview Questions & Answers

### Spring Boot Core

**Q: What is Spring Boot auto-configuration and how does it work?**

A: Spring Boot scans the classpath for libraries and automatically configures beans using `@ConditionalOnClass`, `@ConditionalOnProperty`, and `@ConditionalOnMissingBean`. For example, when `spring-boot-starter-data-redis` is on the classpath, Spring auto-creates `RedisConnectionFactory` and `RedisTemplate` beans. The configurations are registered in `META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports`. In this project, Redis, JPA, Kafka, and Actuator are all auto-configured — we never define these beans manually.

---

**Q: Explain `@ConditionalOnProperty` with an example.**

A: It enables a bean only when a specific property is set. Example: `@ConditionalOnProperty(name = "feature.notifications.enabled", havingValue = "true")` — the notification bean is only created if that property is `true` in `application.yml`. In this project we could gate the auto-apply feature behind a property flag.

---

**Q: How does `BeanPostProcessor` work and what is circular dependency?**

A: `BeanPostProcessor` intercepts bean creation — it can modify beans before (`postProcessBeforeInitialization`) or after (`postProcessAfterInitialization`) initialization. Spring uses it internally for AOP proxying, `@Autowired` injection, and Resilience4j circuit breaker weaving.

Circular dependency happens when Bean A needs Bean B and Bean B needs Bean A. Spring resolves this for setter injection using a 3-level cache but throws `BeanCurrentlyInCreationException` for constructor injection. Best fix: refactor to break the cycle using `@Lazy` or restructuring dependencies.

---

**Q: Difference between `@SpringBootTest`, `@WebMvcTest`, and `@DataJpaTest`?**

A: `@SpringBootTest` loads the full application context — slow (15-30s), used for integration tests. `@WebMvcTest` loads only the web layer (controllers, filters, security) without the service or repository layer — fast, used to test controller logic in isolation. `@DataJpaTest` loads only JPA repositories and an embedded DB — tests SQL queries without the web layer. In this project, `OrderServiceTest` uses `@ExtendWith(MockitoExtension.class)` which loads nothing — pure unit test with mocks, runs in milliseconds.

---

**Q: How does `@Transactional` work? What is propagation?**

A: `@Transactional` wraps a method in a database transaction — if it succeeds, commits; if any unchecked exception is thrown, rolls back. Spring uses AOP to wrap the method in a proxy.

Propagation defines how transactions compose: `REQUIRED` (default) — joins existing or creates new. `REQUIRES_NEW` — always creates new, suspends existing. `NESTED` — runs in a savepoint within the outer transaction.

In this project, `placeOrder()` is `@Transactional` — if saving the order succeeds but Kafka publish fails, the order is still committed (we handle Kafka separately to avoid distributed transaction issues).

---

### Security & JWT

**Q: How does JWT authentication work in this project?**

A: On login, `AuthService` generates a JWT signed with HMAC-SHA256 containing the user's email and roles in the payload. The client sends it as `Authorization: Bearer <token>` on every request. `JwtAuthenticationFilter` (a `OncePerRequestFilter`) intercepts every request, extracts the token, validates the signature and expiry using `JwtService`, and populates `SecurityContextHolder` with the user's authentication. Downstream services read from `SecurityContextHolder` for `@PreAuthorize` checks.

---

**Q: Why JWT over session-based auth in microservices?**

A: Sessions require a shared session store (like Redis) or sticky routing — both add infrastructure complexity. JWT is stateless — each service can validate the token independently without calling a central auth server, eliminating a network hop on every request. The trade-off is that JWT cannot be invalidated before expiry without a token blacklist.

---

**Q: What is `@PreAuthorize` and how does it work?**

A: `@PreAuthorize` is method-level security enabled by `@EnableMethodSecurity`. It evaluates a Spring Expression Language (SpEL) expression before the method runs. Examples: `@PreAuthorize("hasRole('ADMIN')")` — only ADMIN users. `@PreAuthorize("hasRole('ADMIN') or #userId == authentication.principal.username")` — ADMIN or the user themselves. It uses AOP — Spring wraps the method in a proxy that checks the expression first.

---

### Kafka & Event-Driven

**Q: Why Kafka over RabbitMQ for this project?**

A: We chose Kafka because we needed event replay capability — if a new service (like an analytics service) joins later, it can replay all historical `order.placed` events from the beginning of the topic. RabbitMQ deletes messages after delivery. Kafka also handles higher throughput with partitioning. The trade-off is Kafka has more operational complexity (needs Zookeeper, higher memory).

---

**Q: What is the Saga pattern and how is it implemented here?**

A: Saga is a pattern for managing distributed transactions without 2-phase commit. In Choreography Saga (used here), each service publishes an event when it completes its step, and other services react independently. When an order is placed: order-service saves the order and publishes `OrderPlacedEvent` → notification-service consumes and sends email → inventory-service would consume and reduce stock. No central coordinator. If notification-service is down, the order still succeeds and the event waits in Kafka until notification-service recovers.

---

**Q: How do you handle duplicate Kafka messages?**

A: Kafka guarantees at-least-once delivery — a message can be delivered more than once if a consumer crashes after processing but before committing the offset. We implement idempotency in `NotificationService` by storing a processed `eventId` in Redis with 24h TTL. Before processing, `isAlreadyProcessed(eventId)` checks Redis — if already processed, skip. After processing, `markProcessed(eventId)` writes to Redis. This ensures exactly one email per order regardless of retries.

---

### Resilience & Caching

**Q: Explain Circuit Breaker states and configuration in this project.**

A: Circuit Breaker has 3 states: CLOSED (normal, all calls pass through), OPEN (calls fail immediately with fallback, no real calls made), HALF_OPEN (test phase — a few calls allowed to check if service recovered).

Configuration in this project: `sliding-window-size=10` — monitors last 10 calls. `failure-rate-threshold=50%` — opens if 5/10 calls fail. `wait-duration-in-open-state=10s` — stays open 10 seconds. `permitted-calls-in-half-open=3` — allows 3 test calls. If those 3 succeed, circuit closes. We use `@CircuitBreaker(name="product-service", fallbackMethod="fetchProductsFallback")` on the product validation call in order-service.

---

**Q: Explain multi-level caching strategy — Caffeine + Redis.**

A: Two cache levels: L1 is Caffeine (in-process, per JVM instance, sub-millisecond reads, 500 entries max, 60s TTL). L2 is Redis (distributed, shared across all instances, 10min TTL). On a cache read: Spring checks L1 first → if miss, checks L2 → if miss, hits the DB. This minimises network hops for hot data on the same instance, while Redis handles cross-instance sharing.

Trade-off: L1 can serve stale data for up to 60 seconds across instances. Acceptable for product catalog. Not acceptable for stock — `checkAndReduceStock()` bypasses all caches and hits the DB directly.

---

**Q: Why does `checkAndReduceStock()` bypass the cache?**

A: If we cached stock levels, we could serve a stale "50 in stock" from cache when the real DB has 0. Multiple users could simultaneously see 1 item available, all place orders, and we'd oversell. Stock is a write-heavy, correctness-critical field — cache invalidation on every order would defeat the purpose. Instead we use a `@Modifying` JPA query with an atomic SQL update: `UPDATE products SET stock = stock - :quantity WHERE id = :id AND stock >= :quantity`. If stock is insufficient, 0 rows updated and we reject the order.

---

### Java 21 & Performance

**Q: What are Virtual Threads and why did you use them?**

A: Virtual Threads (Project Loom, Java 21) are JVM-managed lightweight threads. Platform threads are OS-managed, cost ~1MB each, and block the OS thread during I/O. Virtual threads cost ~few KB, are scheduled by the JVM, and park (not block) during I/O — the carrier OS thread is released and can serve another virtual thread while waiting.

For a microservice doing many DB queries and HTTP calls, 99% of time is I/O waiting. Virtual threads let us handle far more concurrent requests with the same hardware. Enabled with one line: `spring.threads.virtual.enabled: true` in Spring Boot 3.2+.

---

**Q: What is GraalVM Native Image and how would it help here?**

A: GraalVM compiles Java bytecode ahead-of-time (AOT) into a native executable. Benefits: 10-100x faster startup (milliseconds vs seconds), lower memory footprint. Useful for serverless/FaaS where cold starts matter. Trade-off: longer build time, no dynamic class loading, requires reflection configuration. In Spring Boot 3.x: `mvn -Pnative spring-boot:build-image` to build native container images.

---

### Database & Migrations

**Q: Why Flyway over `hibernate.ddl-auto=update`?**

A: `ddl-auto=update` is dangerous in production — it modifies schema silently, cannot be rolled back, has no audit history, and can drop columns on rename. Flyway gives version-controlled SQL migrations stored in source code, reviewed in PRs, tracked in `flyway_schema_history`, and executed exactly once per environment. It enforces a clear contract: schema changes are code changes.

**Q: What is a distributed transaction and why did you avoid 2PC?**

A: 2-phase commit (2PC) coordinates a single transaction across multiple databases — both must commit or both rollback. Problem: it holds database locks across network calls, is slow, and if the coordinator crashes mid-way it can leave databases in an inconsistent state. In microservices, services own their own databases — 2PC would require tight coupling. Instead, we use Saga pattern with eventual consistency — each service commits its own transaction and compensates via events if something goes wrong.

---

### System Design

**Q: How would you scale this system to handle 10x traffic?**

A: Horizontally scale stateless services (product, order, identity) — add more container instances, load balancer distributes traffic via Eureka. Kafka partitions allow parallel consumers — add more notification-service instances. PostgreSQL — add read replicas for read-heavy services. Redis cluster for distributed caching. API Gateway rate limiting protects backend from traffic spikes. Circuit Breakers prevent one slow service from cascading failures.

---

**Q: How do you debug a production issue — what tools do you use?**

A: First check Grafana dashboards for anomalies in error rates, latency, or JVM memory. Check Zipkin for slow distributed traces — pinpoint which service is the bottleneck. Check application logs via `docker compose logs <service>`. For memory leaks: `jmap -dump:format=b,file=heap.hprof <pid>` to capture heap dump, load in Eclipse MAT to identify retained objects. For CPU issues: `jstack <pid>` for thread dump — look for BLOCKED threads. `/actuator/metrics` for live JVM metrics.

---

**Q: Tell me about a production incident you handled.**

A: Template answer — *"We had a memory leak in order-service. Orders were processing fine but memory usage kept climbing. I captured a heap dump using jmap, analysed it in Eclipse MAT and found a cache (Caffeine) was configured without a size limit — it was accumulating all order objects forever. Fixed by adding maximumSize=500 and expireAfterWrite=60s to the Caffeine config. Verified the fix by watching /actuator/metrics/jvm.memory.used — it stabilised after deployment. Also added the RedisCacheHealthIndicator so we'd catch Redis issues proactively."*

---

## Quick Reference — Technologies Used

| Technology | Version | Why chosen |
|---|---|---|
| Java | 21 | Virtual threads, modern switch expressions |
| Spring Boot | 3.2.5 | Jakarta EE, AOT support, improved observability |
| Spring Cloud Gateway | 2023.0.1 | Non-blocking (WebFlux), rate limiting |
| Netflix Eureka | 2023.0.1 | Service discovery, load balancing |
| Apache Kafka | 7.6.0 | High throughput, event replay, fan-out |
| Redis | 7 | Distributed cache, idempotency store |
| PostgreSQL | 16 | Reliable ACID transactions |
| Flyway | 9.x | Version-controlled DB migrations |
| Resilience4j | 2.2.0 | Circuit Breaker, Retry (Spring-native) |
| Micrometer | Latest | Metrics, distributed tracing |
| Prometheus + Grafana | Latest | Metrics scraping and visualisation |
| Zipkin | Latest | Distributed trace storage and UI |
| Docker Compose | Latest | Local orchestration |
| jjwt | 0.12.5 | JWT generation and validation |

---

*Built by Badri Sriharikota — Java · Spring Boot · GCP · GenAI — 3.8 Years*

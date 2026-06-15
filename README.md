# fw-surprisebox-service

[← FoodWise platform overview](https://github.com/tapok332/foodwise-platform)

Inventory and reservation service for FoodWise surprise boxes (unsold food rescue bags).

![Java 25](https://img.shields.io/badge/Java-25-blue?logo=openjdk)
![Spring Boot 4.0.5](https://img.shields.io/badge/Spring%20Boot-4.0.5-6DB33F?logo=springboot)
![PostgreSQL 16](https://img.shields.io/badge/PostgreSQL-16-336791?logo=postgresql)
![Kafka 3.9](https://img.shields.io/badge/Kafka-3.9-231F20?logo=apachekafka)
![Port 8084](https://img.shields.io/badge/port-8084-lightgrey)

---

## Overview

`fw-surprisebox-service` owns the lifecycle of surprise boxes and their reservations. A surprise box represents
discounted food a store offers at end-of-day to reduce waste. The service handles:

- Geo-proximity discovery of available boxes (PostgreSQL `earthdistance` extension).
- Atomic stock management that prevents overselling under concurrent load.
- Time-bounded reservations with automatic expiry and stock restoration.
- Publishing domain events to downstream services via the Transactional Outbox pattern.
- An internal lane (no gateway exposure) for order-service to query box details and reserve a box for an order awaiting payment ([ADR 0015](../docs/decisions/0015-reserve-then-order-saga.md)).

---

## Architecture

The service follows **hexagonal architecture (ports & adapters)** with a separate, framework-free domain model — see [ADR 0014](https://github.com/tapok332/foodwise-platform) for the platform-wide decision.

```
kh.karazin.foodwise.surprisebox/
├── domain/              # pure Java: SurpriseBox & Reservation aggregates, VO ids, ReservationStatus
│                        #   — restoreStock, the 15-minute reservation window, status transitions
├── application/
│   ├── port/in/         # SurpriseBoxUseCase, ReservationLifecycleUseCase (+ commands)
│   ├── port/out/        # SurpriseBoxRepository, ReservationRepository, SurpriseBoxEventPublisher
│   └── usecase/         # SurpriseBoxService, ReservationLifecycleService — @Transactional boundaries
├── adapter/
│   ├── in/rest/         # SurpriseBox / Internal controllers, wire DTOs, explicit SurpriseBoxRestMapper
│   ├── in/kafka/        # SurpriseBoxEventConsumer (order.completed / order.cancelled)
│   ├── in/scheduler/    # ReservationExpirationScheduler (30 s cadence)
│   └── out/
│       ├── persistence/ # JPA entities, Spring Data repos, persistence adapters
│       ├── client/      # StoreServiceClient (Resilience4j; reserved for store denormalisation)
│       └── messaging/   # SurpriseBoxEventPublisherAdapter (transactional outbox)
└── config/              # Spring wiring: security, Kafka, RestClient
```

Layer rules are enforced by [`HexagonalArchitectureTest`](src/test/java/kh/karazin/foodwise/surprisebox/architecture/HexagonalArchitectureTest.java) (ArchUnit, runs in `gradlew test` and CI): `domain` depends on no framework and no outer layer (the only sanctioned exception is the shared `Money` value object); `application` talks to the outside world only through ports; `@RestController` / `@KafkaListener` / `@Entity` types exist only in their adapter packages.

The oversell guard is deliberately kept at the persistence boundary — an atomic conditional `UPDATE ... WHERE stock > 0` exposed as `SurpriseBoxRepository.decrementStockIfAvailable` — rather than an in-memory aggregate check, so concurrent reservations on the last unit cannot both succeed. The `Reservation` aggregate owns the 15-minute window; `SurpriseBox.restoreStock` handles the expiry / cancellation increment.

---

## Engineering Highlights

### Reservation Lifecycle

A reservation has four terminal states: `ACTIVE → COMPLETED | EXPIRED | CANCELLED`.

```mermaid
stateDiagram-v2
    [*] --> ACTIVE : reserve (standalone or order-driven)\nstock atomically decremented
    ACTIVE --> COMPLETED : Kafka order.completed\n(handleOrderCompleted)
    ACTIVE --> CANCELLED : Kafka order.cancelled\n(order-scoped, restore-once)
    ACTIVE --> EXPIRED : ReservationExpirationScheduler\n(every 30 s)\nstock restored
    COMPLETED --> CANCELLED : Kafka order.cancelled\n(refund / cancel after payment)
```

Two creation paths share the oversell-safe core (`SurpriseBoxService.decrementAndReserve`):

- **Standalone** (`reserve`, `POST /{boxId}/reserve`): rejects if an `ACTIVE` reservation already exists for the `(boxId, profileId)` pair; `orderId` is `null`.
- **Order-driven** (`reserveForOrder`, internal `POST /{boxId}/reserve`): no duplicate guard (each order holds its own unit); the reservation is linked to the order via `order_id` ([ADR 0015](../docs/decisions/0015-reserve-then-order-saga.md)).

Both then: atomic decrement via native UPDATE `WHERE stock > 0` (0 rows → `409`); persist with `expiresAt = now + 15 min`; publish `surprise-box.reserved` (carrying the reservation's `orderId`) and `surprise-box.stock-updated` through `OutboxPublisher`. A reservation **holds** stock while `ACTIVE`/`COMPLETED` and **releases** it exactly once on transition to `EXPIRED`/`CANCELLED` — keeping stock single-sourced.

Expiry path (`ReservationExpirationScheduler`, `@Scheduled(fixedDelay = 30_000)` → `ReservationLifecycleService.expireOverdueReservations`):

- Queries all `ACTIVE` reservations whose `expiresAt` is in the past.
- Sets status `EXPIRED`, increments `box.stock + 1`, publishes `reservation.expired` event.
- All mutations are in a single `@Transactional` use-case method.

### Oversell Prevention

`SurpriseBoxJpaRepository.decrementStockForAvailableBox` (behind the `SurpriseBoxRepository.decrementStockIfAvailable` port) issues a single native SQL UPDATE:

```sql
UPDATE surprise_boxes
SET stock = stock - 1, updated_at = NOW()
WHERE id = :boxId AND stock > 0
```

The method returns the affected-row count. Zero rows means no stock; the service throws `RESOURCE_UNAVAILABLE`
immediately without a separate SELECT, eliminating the TOCTOU race.

### Geo-proximity Search

`GET /surprise-boxes?lat=&lng=&radius=` uses the PostgreSQL `earthdistance` + `cube` extensions
(`SurpriseBoxJpaRepository.findNearbyBoxesWithAvailableStock`). Results are ordered by ascending distance.
Default radius is 5 000 m; max is 50 000 m (validated with `@Max`).

### Kafka — Reliability

- **Producer**: idempotent (`enable.idempotence=true`), `acks=all`, transactional prefix `surprisebox-tx-`, 3 retries.
- **Consumer**: manual-immediate ACK mode, concurrency 3, plugged into the shared
  `KafkaErrorHandlerConfig` (fw-common): exponential backoff retries → dead-letter topic (`<topic>.DLT`) on
  exhaustion. No silent swallowing of consumer failures.
- **Idempotency**: `IdempotentConsumer.processIfNew` deduplicates by `eventId` + `eventType` using the
  `processed_events` table, making `handleOrderCompleted` and `handleOrderCancelled` safe to replay.
- **Outbox**: events are written to `outbox_events` in the same DB transaction as the business mutation;
  `OutboxPublisher` flushes them to Kafka asynchronously.

### Resilience4j — Store-service Client

`StoreServiceClient` wraps Spring Boot 6 `RestClient` with a `@CircuitBreaker(name = "storeServiceCircuitBreaker")`.
Configuration (from `application.yml`): sliding window 10, failure threshold 50 %, wait-in-open 10 s. On open or
any exception the fallback returns `null`, allowing box creation to proceed without store-service
(store fields are denormalized at write time and not re-fetched on reads).

4xx responses from store-service are surfaced as typed `FoodWiseException` through the programmatic
custom `RestClient` error handler, so callers receive `ENTITY_NOT_FOUND` / `INVALID_REQUEST` rather
than a generic 500.

### Typed Internal DTOs

`InternalSurpriseBoxController` returns `InternalSurpriseBoxDto` (fw-common) — a minimal projection
(`id`, `title`, `price`, `stock`, `imageUrl`, `StoreRef`, `InternalLocationDto`) with no `ApiResponse` envelope.
Fields not consumed by order-service (`description`, `retailPrice`, `pickup*`, `rating`, `category`) are
intentionally absent. The schema is the contract between services, not the public-facing `SurpriseBoxDto`.

---

## API

| Method | Path | Auth | Description |
|--------|------|------|-------------|
| `GET` | `/surprise-boxes` | Public | Geo-proximity search (`lat`, `lng`, `radius` params) |
| `GET` | `/surprise-boxes/{boxId}` | Public | Single box by ID |
| `GET` | `/surprise-boxes/store/{storeId}` | Public | All boxes for a store (plain list) |
| `POST` | `/surprise-boxes` | `ADMIN` role | Create box (seed / admin) |
| `POST` | `/surprise-boxes/{boxId}/reserve` | JWT + `X-User-Id` header | Reserve a box |
| `GET` | `/internal/surprise-boxes/{boxId}` | Internal secret header | Typed internal lookup (order-service) |
| `POST` | `/internal/surprise-boxes/{boxId}/reserve` | Internal secret header | Order-driven reservation: holds stock for an order awaiting payment ([ADR 0015](../docs/decisions/0015-reserve-then-order-saga.md)) |

Gateway routes all `/surprise-boxes/**` traffic to port `8084`. `/internal/**` is not exposed through the
gateway; calls originate service-to-service with the `INTERNAL_SERVICE_SECRET` header.

---

## Events

### Produced

| Topic | Trigger |
|-------|---------|
| `surprise-box.reserved` | Successful reservation (`BoxReservedPayload`; `orderId` set for order-driven reservations, `null` for standalone) |
| `surprise-box.stock-updated` | Any stock change (`StockUpdatedPayload`) |
| `reservation.expired` | Scheduler expires a stale reservation (`ReservationExpiredPayload`; carries `orderId` so order-service can cancel the order) |

### Consumed

| Topic | Handler | Effect |
|-------|---------|--------|
| `order.completed` | `SurpriseBoxEventConsumer.handleOrderCompleted` | Marks active reservation `COMPLETED` |
| `order.cancelled` | `SurpriseBoxEventConsumer.handleOrderCancelled` | Order-scoped: cancels the order's reservation and restores its stock — restore-once, so the expiry → cancel loop never double-restores ([ADR 0015](../docs/decisions/0015-reserve-then-order-saga.md)) |

---

## Data Model

Schema `public`, database `foodwise_surprisebox`. Two main tables managed by Flyway (`V1`, `V2`):

**`surprise_boxes`**

| Column | Type | Notes |
|--------|------|-------|
| `id` | `UUID` | PK, `uuid_generate_v4()` |
| `store_id` | `UUID` | Denormalized FK (no DB foreign key to store schema) |
| `store_lat` / `store_lng` | `DOUBLE PRECISION` | Denormalized for `earthdistance` queries |
| `price_amount_minor` / `price_currency` | `BIGINT` / `VARCHAR(3)` | `Money` value object — minor units + ISO-4217 |
| `retail_price_amount_minor` / `retail_price_currency` | `BIGINT` / `VARCHAR(3)` | For computed `discountPercentage` |
| `stock` | `INTEGER` | Default 0; partial index `WHERE stock > 0` |
| `recommended` | `BOOLEAN` | Partial index `WHERE recommended = TRUE` |

`discountPercentage` is a `@Transient` computed field on the entity — not stored.

**`surprise_box_reservations`**

| Column | Type | Notes |
|--------|------|-------|
| `id` | `UUID` | PK |
| `box_id` | `UUID` | FK → `surprise_boxes(id) ON DELETE CASCADE` |
| `profile_id` | `UUID` | Owner; no FK (cross-schema) |
| `status` | `VARCHAR(50)` | `ACTIVE | COMPLETED | EXPIRED | CANCELLED` |
| `expires_at` | `TIMESTAMPTZ` | Partial index `WHERE status = 'ACTIVE'` |
| `order_id` | `UUID` | Nullable — set for order-driven reservations (`V2`, ADR 0015); partial index `WHERE order_id IS NOT NULL` |

Additional tables: `outbox_events` (Transactional Outbox), `processed_events` (idempotency dedup).

PostgreSQL extensions required: `uuid-ossp`, `postgis`, `cube`, `earthdistance`.

---

## Configuration

| Environment Variable | Default (dev) | Description |
|---------------------|---------------|-------------|
| `SPRING_DATASOURCE_URL` | `jdbc:postgresql://localhost:5432/foodwise_surprisebox` | PostgreSQL JDBC URL |
| `SPRING_DATASOURCE_USERNAME` | `tapok332` | DB user |
| `SPRING_DATASOURCE_PASSWORD` | `admin` | DB password |
| `SPRING_KAFKA_BOOTSTRAP_SERVERS` | `localhost:9092` | Kafka brokers |
| `INTERNAL_SERVICE_SECRET` | _(required)_ | Shared secret for `/internal/**` auth filter |
| `SWAGGER_ENABLED` | `false` | Enable Swagger UI at `/swagger-ui.html` |

Production values are injected via docker-compose env file or Kubernetes secrets.

---

## Running

**Full stack (recommended)**

```bash
# From the project root
docker compose up -d
# Gateway available at http://localhost:8080
# surprise-boxes: http://localhost:8080/surprise-boxes?lat=50.45&lng=30.52&radius=5000
```

**Standalone**

```bash
cd fw-surprisebox-service

# Prerequisites: PostgreSQL on 5432 (database foodwise_surprisebox), Kafka on 9092
export INTERNAL_SERVICE_SECRET=dev-secret

./mvnw spring-boot:run
# Listening on :8084
```

Flyway migrations run automatically on startup and create all tables and indexes.

---

## Testing

```
src/test/
├── SurpriseBoxApplicationTests.java          # Spring context loads
├── SurpriseBoxMoneyPersistenceIT.java        # Money VO round-trip (Testcontainers + PostgreSQL)
├── client/StoreServiceClientTest.java        # Circuit-breaker fallback with MockServer
├── controller/InternalSurpriseBoxControllerTest.java  # Internal endpoint contract
├── controller/SurpriseBoxControllerSecurityTest.java  # @PreAuthorize rules
└── service/SurpriseBoxServiceCreateTest.java # Box creation unit test
```

Integration tests (`*IT`) run against a real PostgreSQL container via Testcontainers — no H2.

```bash
./mvnw verify
```


# ✈️ Flight Price Alert API

A **production-grade REST API** for monitoring flight prices and triggering user alerts — built with the same patterns used in real-world travel platforms like Hopper, Kayak, and Google Flights.

When a route drops to (or below) a user's target price, an event is published to **Kafka** for downstream notification services to consume.

---

## 🏗️ Architecture

```
┌─────────────────────┐    REST     ┌──────────────────────────┐
│   API Consumer      │ ──────────► │  AlertController         │
│ (mobile app / web)  │             │  PriceFeedController     │
└─────────────────────┘             └──────────┬───────────────┘
                                               │
                                       ┌───────▼────────┐
                                       │  AlertService  │  ← Core business logic
                                       └───────┬────────┘
                                    ┌──────────┼──────────┐
                              ┌─────▼──┐  ┌───▼───┐  ┌───▼──────────────┐
                              │  JPA   │  │Kafka  │  │  Scheduler        │
                              │  H2/PG │  │Publish│  │  (price re-check) │
                              └────────┘  └───────┘  └──────────────────┘
```

**Key design choices:**
- **Thin controllers** — zero business logic, pure HTTP translation
- **Event-driven alerts** — Kafka publish after DB commit (no ghost events)
- **Idempotent producer** — `enable.idempotence=true`, `acks=all`, `retries=3`
- **RFC 7807 error responses** — consistent Problem Details across all endpoints
- **Scheduled + eager evaluation** — alerts checked on price update AND periodically

---

## 🚀 Running Locally

### Prerequisites
- Java 17+
- Maven 3.9+
- Docker + Docker Compose (for Kafka)

### Option 1: API only (no Kafka — uses H2 in-memory DB)

```bash
git clone https://github.com/samuelbullon/flight-price-alert-api
cd flight-price-alert-api
mvn spring-boot:run
```

Open Swagger UI: [http://localhost:8080/swagger-ui.html](http://localhost:8080/swagger-ui.html)

> **Note:** Without Kafka, the app starts but alert trigger events are logged (not published). This is intentional for local dev.

### Option 2: Full stack with Kafka

```bash
docker-compose up
```

- API: [http://localhost:8080/swagger-ui.html](http://localhost:8080/swagger-ui.html)
- Kafka UI: [http://localhost:8090](http://localhost:8090) ← browse the `alert.triggered` topic

---

## 📡 API Reference

All endpoints require `X-User-Id` header (simulates JWT identity in production).

### Create an Alert
```http
POST /api/v1/alerts
X-User-Id: user-123
Content-Type: application/json

{
  "origin": "MTY",
  "destination": "JFK",
  "targetPrice": 300.00,
  "currency": "USD"
}
```

### List My Alerts
```http
GET /api/v1/alerts
X-User-Id: user-123
```

### Get a Specific Alert
```http
GET /api/v1/alerts/{alertId}
X-User-Id: user-123
```

### Cancel an Alert
```http
DELETE /api/v1/alerts/{alertId}
X-User-Id: user-123
```

### Simulate a Price Drop (triggers alert evaluation)
```http
POST /api/v1/prices/update
Content-Type: application/json

{
  "origin": "MTY",
  "destination": "JFK",
  "newPrice": 250.00,
  "currency": "USD"
}
```

---

## 🔔 Alert Lifecycle

```
ACTIVE ──► TRIGGERED   (price met — Kafka event published)
ACTIVE ──► EXPIRED     (user cancelled)
```

**State transitions are enforced in the service layer.** Cancelling a `TRIGGERED` or `EXPIRED` alert returns `409 Conflict`.

---

## 📨 Kafka Event Schema

Topic: `alert.triggered`  
Key: `alertId` (ensures ordering per alert, one partition handles one alert)

```json
{
  "alertId": "550e8400-e29b-41d4-a716-446655440000",
  "userId": "user-123",
  "origin": "MTY",
  "destination": "JFK",
  "targetPrice": 300.00,
  "actualPrice": 249.99,
  "currency": "USD",
  "savingsAmount": 50.01,
  "savingsPercent": 16.67,
  "triggeredAt": "2026-05-13T10:00:00Z",
  "eventSource": "price-check-scheduler"
}
```

Downstream consumers can subscribe to `alert.triggered` to handle:
- Push notifications
- Email delivery
- In-app notification store
- Analytics / price trend logging

---

## 🧪 Running Tests

```bash
mvn test
```

Tests cover:
- `AlertService` — unit tests with Mockito (all state transitions, edge cases)
- `AlertController` — `@WebMvcTest` slice tests (HTTP behavior, validation)

---

## 🛠️ Tech Stack

| Layer | Technology |
|---|---|
| Language | Java 17 |
| Framework | Spring Boot 3.2 |
| Messaging | Apache Kafka |
| Persistence | Spring Data JPA / H2 (dev) / PostgreSQL (prod) |
| Validation | Bean Validation (Jakarta) |
| API Docs | SpringDoc OpenAPI 3 / Swagger UI |
| Build | Maven |
| CI | GitHub Actions |
| Containers | Docker / Docker Compose |

---

## 🗺️ Production Roadmap

- [ ] Replace `X-User-Id` header with JWT / OAuth2 resource server
- [ ] Swap H2 for PostgreSQL with Flyway migrations
- [ ] Add Kafka consumer (dead letter queue + retry)
- [ ] AWS deployment: ECS Fargate + MSK (managed Kafka) + RDS
- [ ] Expose `/metrics` to Prometheus + Grafana dashboard
- [ ] Rate limiting per user (Bucket4j)
- [ ] Multi-currency support with FX rate integration

---

## 👤 Author

**Samuel Bullon** — Backend Engineer | Java · Spring Boot · Kafka · AWS  
🔗 [LinkedIn](https://linkedin.com/in/samuelbullon) · [GitHub](https://github.com/samuelbullon)

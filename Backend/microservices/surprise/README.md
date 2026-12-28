# Surprise Basket Marketplace Service

FoodRescue TN microservice that lets restaurants and bakeries sell unsold food as discounted **surprise baskets**. Citizens reserve baskets, pay (simulated), receive a pickup code, and collect the basket at the shop.

| | |
| --- | --- |
| Port | `8086` |
| Eureka name | `SURPRISE` (instance id `Surprise:<ip>:8086`) |
| Gateway route | `Path=/api/surprise-baskets/**` → `lb://SURPRISE` |
| Database | PostgreSQL `surprise_basket_db` (own database, Flyway migrations) |
| Stack | Java 17, Spring Boot 4.1.2, Spring Data JPA, Flyway, Bean Validation, springdoc-openapi, Eureka client, Actuator |

## Architecture inside the service

```text
controllers/   REST endpoints, HTTP status codes, @Valid on request bodies
dto/           request/response records (validation rules + Swagger examples)
service/       business rules, transactions
repository/    Spring Data JPA
entity/        JPA entities + status enums
exception/     custom exceptions + GlobalExceptionHandler (Problem Details)
config/        OpenAPI (bearer token security scheme)
health/        custom health indicator (checks the 5 tables exist)
security/      Keycloak token, roles, current user
client/        OpenFeign client of the Donation service
messaging/     events for RabbitMQ (outbox)
```

Controllers never touch repositories; entities never leave the service layer (they are mapped to DTOs).

## Data model

```text
SurpriseBasket 1 ── * BasketDescription
SurpriseBasket 1 ── * BasketOrder 1 ── 0..1 PickupCode
                                  1 ── 0..1 PaymentSimulation
```

`offerId` and `foodItemId` (Donation service) and `buyerUserId` (Keycloak) are external ids only: no foreign key to another service's database.

## Links with the other services

| With | How | When |
| --- | --- | --- |
| Donation | OpenFeign `GET /api/offers/{id}` | a basket is created: the offer must be available and have enough kg |
| Donation | OpenFeign `POST /api/offers/{id}/reservations` | a citizen orders: the kg are reserved. If Donation refuses (409) or is down (**503**), the order is rolled back |
| Donation | OpenFeign `POST /api/reservations/{id}/release` | an order is cancelled |
| Impact | RabbitMQ `basket.collected` | a basket is collected |

Feign finds Donation by its Eureka name and uses this service's own Keycloak account (`ServiceTokenConfig`). The event is saved in `outbox_events` in the same transaction as the order, then sent by `OutboxPublisher`: if RabbitMQ is down it is sent later.

## API

All endpoints are under `/api/surprise-baskets`.

Reading needs a token. Managing baskets and collecting orders needs the role `DONOR`; ordering, paying and cancelling an order needs `CITIZEN`. `ADMIN` can do everything. Without a token: **401**; with the wrong role: **403**.

| Method | Path | Success | Errors |
| --- | --- | --- | --- |
| POST | `/` | 201 + `Location` | 400, 409, 503 |
| GET | `/?governorate=&status=` | 200 | 400 |
| GET | `/{id}` | 200 | 404 |
| PUT | `/{id}` | 200 | 400, 404, 409, 503 |
| POST | `/{id}/cancel` | 200 | 404, 409 |
| DELETE | `/{id}` | 204 | 404, 409 |
| POST | `/{id}/descriptions` | 201 | 400, 404 |
| GET | `/{id}/descriptions` | 200 | 404 |
| DELETE | `/{id}/descriptions/{descriptionId}` | 204 | 404 |
| POST | `/orders` | 201 + `Location` | 400, 404, 409, 503 |
| GET | `/orders?buyerUserId=&basketId=` | 200 | 400 |
| GET | `/orders/{id}` | 200 | 404 |
| POST | `/orders/{id}/pay` | 200 | 404, 409 |
| POST | `/orders/{id}/collect` | 200 | 400, 404, 409 |
| POST | `/orders/{id}/cancel` | 200 | 404, 409, 503 |
| GET | `/hello` | 200 | – |

### Business rules

- A basket with stock `0` is `SOLD_OUT`; with stock > 0 it is `AVAILABLE`.
- An order is accepted only if the basket is `AVAILABLE` and has enough stock (otherwise **409**). The basket row is locked during the order (`PESSIMISTIC_WRITE`) so two buyers cannot take the same last basket.
- `totalPrice = price × quantity`. Each order gets a unique 8-character pickup code valid 24 h (`PICKUP_CODE_VALIDITY_HOURS`) and a `PENDING` payment simulation.
- Order lifecycle: `RESERVED → PAID → COLLECTED`, or `RESERVED/PAID → CANCELLED` (stock is given back, a sold-out basket becomes available again).
- Collect needs a `PAID` order and the right code (wrong code → **400**, expired code → **409**).
- The buyer is the user of the token. A citizen only sees their own orders; the shop sees the orders without the pickup code.
- A cancelled basket cannot be edited. The offer, food item and weight of a basket cannot change while it has active orders. A basket with active orders cannot be cancelled. A basket that was ever ordered cannot be deleted (kept for history) → **409**, cancel it instead.

### Errors (Problem Details, RFC 9457)

Every error is `application/problem+json`:

```json
{
  "type": "/problems/validation",
  "title": "Validation failed",
  "status": 400,
  "detail": "One or more fields are invalid",
  "instance": "/api/surprise-baskets",
  "errors": { "name": "name is required", "price": "price must be at least 0.50 TND" }
}
```

## API documentation (Swagger)

The docs are served under the service prefix, so the Gateway route `/api/surprise-baskets/**` also exposes them:

| | Direct | Through the Gateway |
| --- | --- | --- |
| Swagger UI | http://localhost:8086/api/surprise-baskets/swagger-ui.html | `http://<gateway>/api/surprise-baskets/swagger-ui.html` |
| OpenAPI JSON | http://localhost:8086/api/surprise-baskets/v3/api-docs | `http://<gateway>/api/surprise-baskets/v3/api-docs` |

`server.forward-headers-strategy=framework` makes Swagger use the Gateway URL for "Try it out". To call a secured endpoint: get a Keycloak access token, click **Authorize**, paste the token (without `Bearer `), then **Try it out**. The token is checked by the Gateway, then again by this service with the role.

## Monitoring

Metrics are exposed for Prometheus at http://localhost:8086/actuator/prometheus (tagged `application=Surprise`, with latency histograms). Prometheus and Grafana run from `Backend/monitoring`; see [TOOLS_AND_PORTS.md](../../TOOLS_AND_PORTS.md) for all ports, URLs and logins.

## Run

With all the other services: see [RUN_GUIDE.md](../../RUN_GUIDE.md). To run only this one from the IDE and the rest with the script:

```powershell
cd Backend
.\start-all.ps1 -Build -Skip surprise
```

Then start `SurpriseApplication`. The default settings already point to the project's databases, Keycloak, RabbitMQ and Eureka.

## Configuration

| Variable | Default |
| --- | --- |
| `DB_URL` | `jdbc:postgresql://localhost:5540/surprise_basket_db` |
| `DB_USERNAME` / `DB_PASSWORD` | `surprise_basket` / `surprise_local_dev` (local development only) |
| `SERVER_PORT` | `8086` |
| `EUREKA_ENABLED` | `true` |
| `KEYCLOAK_ISSUER_URI`, `KEYCLOAK_JWK_SET_URI`, `KEYCLOAK_TOKEN_URI` | realm `foodrescue` on `http://localhost:8180` |
| `RABBITMQ_HOST`, `RABBITMQ_PORT`, `RABBITMQ_USER`, `RABBITMQ_PASSWORD` | `localhost`, `5672`, `foodrescue`, `foodrescue` |
| `EUREKA_SERVER_URL` | `http://127.0.0.1:8761/eureka/` |
| `SERVICE_IP` | `127.0.0.1` (IP registered in Eureka) |
| `PICKUP_CODE_VALIDITY_HOURS` | `24` |
| `TEST_DB_URL` | `jdbc:postgresql://127.0.0.1:5546/surprise_basket_test_db` |

## Tests

```powershell
.\mvnw.cmd test      # unit + controller tests, no database needed
.\mvnw.cmd verify    # + PostgreSQL integration tests (needs surprise_basket_test_db)
```

Create the test database once: `docker compose exec postgres sh -c 'createdb -U "$POSTGRES_USER" surprise_basket_test_db'`.

- `BasketOrderServiceTests`: stock, sold out, overselling, pay/collect, wrong code, cancel.
- `BasketOrderControllerTests`: 400 with field errors, 404, 409, bad UUID, all as Problem Details.
- `SurpriseFlowIT`: full scenario over HTTP (publish → order → pay → collect) and basket CRUD.
- `SurprisePersistenceIT`: migrations, relationships, unique constraints, Actuator.

The Eureka/Actuator workshop is described in [WORKSHOP.md](WORKSHOP.md).

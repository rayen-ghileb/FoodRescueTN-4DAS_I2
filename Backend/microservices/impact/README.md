# Impact Analytics Service

Shared microservice of the team. It turns completed deliveries and collected baskets into figures: kilograms of food saved, meals and CO2e avoided, per month, governorate and donor. It also produces a monthly report and a demand forecast.

| | |
| --- | --- |
| Port | `8084` |
| Eureka name | `IMPACT` (instance id `impact:<ip>:8084`) |
| Gateway route | `/api/impact/**` → `lb://IMPACT` |
| Database | PostgreSQL `impact_db` (own database, Alembic migrations) |
| Stack | Python 3.12, FastAPI, SQLAlchemy, aio-pika (RabbitMQ), py-eureka-client, PyJWT, NumPy |

**Why FastAPI here?** This service only reads events and computes statistics. Python gives us NumPy for the forecast, and Eureka, RabbitMQ and Keycloak all use open protocols, so the service works with the Spring Boot ones without any special case.

## Structure

```text
app/
  routers/        REST endpoints, roles, status codes
  services/       business rules, transactions
  repositories/   SQL queries
  models.py       tables
  schemas.py      request, response and event bodies, with their validation
  messaging.py    RabbitMQ consumer
  discovery.py    Eureka registration and lookup
  partners.py     call to Partner Registry
  security.py     Keycloak token and roles
  errors.py       Problem Details
migrations/       database versions
```

## Run

With all the other services: see [RUN_GUIDE.md](../../RUN_GUIDE.md). From the IDE:

```powershell
cd Backend
docker compose up -d --wait postgres rabbitmq keycloak
cd microservices\impact
python -m venv .venv
.\.venv\Scripts\pip install -r requirements-dev.txt
.\.venv\Scripts\python -m app
```

The tables are created at start-up. Swagger: http://localhost:8090/swagger-ui.html → *Impact Analytics*.

Tests (they need the PostgreSQL container and use a separate `impact_test` database):

```powershell
.\.venv\Scripts\python -m pytest
```

## API

| Method | Path under `/api/impact` | Role | Success | Errors |
| --- | --- | --- | --- | --- |
| GET | `/summary?from=&to=` | any user | 200 | 400 |
| GET | `/governorates?from=&to=` | any user | 200 | 400 |
| GET | `/governorates/{id}` (`sfax`, `sidi-bouzid`) | any user | 200 | 400, 404 |
| GET | `/donors/{donorPartnerId}` | ADMIN, DONOR | 200 | 403, 404 |
| GET | `/leaderboard?period=&limit=` | ADMIN, DONOR | 200 | 400, 403 |
| POST | `/forecast` | ADMIN | 200 | 400, 403 |
| GET | `/forecast?month=` | ADMIN | 200 | 400, 403 |
| GET, POST | `/reports` | ADMIN | 200, 201 | 400, 403, 409 |
| GET, DELETE | `/reports/{id}`, GET `/reports/{id}/download` | ADMIN | 200, 204 | 403, 404 |
| GET, POST | `/conversion-factors` | ADMIN | 200, 201 | 400, 403, 409 |
| GET, PUT, DELETE | `/conversion-factors/{id}` | ADMIN | 200, 204 | 400, 403, 404, 409 |
| GET | `/events?period=&governorate=&page=&size=` | ADMIN | 200 | 400, 403 |
| GET | `/hello` | public | 200 | – |

Without a valid token every endpoint except `/hello` answers **401**. Errors use `application/problem+json`, like the other services.

## Events

The figures come only from RabbitMQ. Exchange `foodrescue.events` (topic, durable), queue `impact.events`:

| Routing key | Producer | Body |
| --- | --- | --- |
| `delivery.completed` | Matching & Pickup | `eventId`, `pickupId`, `foodKg`, `governorate`, `donorPartnerId`, `foodCategory`, `occurredAt` |
| `basket.collected` | Surprise Basket | `eventId`, `orderId`, `foodKg`, `governorate`, `donorPartnerId`, `foodCategory`, `occurredAt` |

Only `eventId`, `pickupId`/`orderId` and `foodKg` are mandatory. Without a governorate the operation is counted under *Unknown*; without a category the `OTHER` factor is used.

To test without the other services:

```powershell
.\.venv\Scripts\python scripts\send_event.py delivery 12.5 Sfax --donor 1 --category BAKERY
```

## Rules

- The event and its monthly totals are written in the same transaction.
- `source_event_id` is unique, and so is the pickup or order: receiving an event twice counts it once.
- The message is acknowledged after the commit. If the database is down, it goes back to the queue. An unreadable message goes to `impact.events.dlq`.
- An event uses the conversion factor in force when it arrives. A factor that was already used cannot be changed or deleted (**409**): a new version is added, and past figures stay the same.
- Months follow the time in Tunisia.
- A report cannot be generated for a future month (**400**) or an empty one (**409**).

### Conversion factors

1 meal = 500 g. CO2e per kilogram: 2.5 by default (FAO, *Food wastage footprint*, 2013); bakery 1.6, dairy 3.2 and vegetables 0.5 (Poore & Nemecek, 2018). They are estimates, and an administrator can add new versions.

### Forecast

The forecast uses the completed months of each governorate, up to 6 months ahead:

| History | Method |
| --- | --- |
| 1–2 months | average |
| 3–23 months | linear trend |
| 24 months or more | linear trend and one level per calendar month, fitted together by least squares |

It predicts the food rescued, which we use as an estimate of the demand.

## If another service is down

| Down | Effect |
| --- | --- |
| Partner Registry | the leaderboard answers with `donorName: null` (2 s timeout) |
| RabbitMQ | the API works with the last figures and reconnects by itself |
| PostgreSQL | **503**, and the events wait in RabbitMQ |
| Eureka | the service keeps running and registers again when it is back |
| Keycloak | tokens signed with a known key still work, otherwise **503** |

## Settings

Environment variables, or a `.env` file; the defaults are in `app/config.py`: `DATABASE_URL`, `RABBITMQ_URL`, `EUREKA_SERVER_URL`, `EUREKA_RENEWAL_SECONDS`, `SERVICE_IP`, `SERVER_PORT`, `BIND_ADDRESS`, `KEYCLOAK_ISSUER_URI`, `KEYCLOAK_JWK_SET_URI`, `SECURITY_ENABLED`.

`SECURITY_ENABLED=false` makes every caller an administrator. It is only for tests on your own computer.

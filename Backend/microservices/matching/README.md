# Matching & Pickup Service

Connects an offer with an association, then follows the pickup until the delivery. Port 8082, `MATCHING-PICKUP-SERVICE` in Eureka, PostgreSQL `matching_db` (Flyway migrations).

## API

| Method | Path | Role | Success | Errors |
| --- | --- | --- | --- | --- |
| POST | `/api/matches` | ASSOCIATION | 201 | 400, 404, 409, 503 |
| GET | `/api/matches?associationId=`, `/api/matches/{id}` | any user | 200 | 404 |
| PATCH | `/api/matches/{id}/cancel` | ASSOCIATION | 200 | 404, 409, 503 |
| POST | `/api/pickups` | ASSOCIATION | 201 | 400, 404, 409 |
| GET | `/api/pickups?driverId=`, `/api/pickups/{id}`, `/api/pickups/{id}/history` | any user | 200 | 404 |
| GET | `/api/pickups/{id}/drivers` | any user | 200 | 404, 503 |
| POST | `/api/pickups/{id}/assign` | ASSOCIATION | 201 | 404, 409, 503 |
| PATCH | `/api/pickups/{id}/status` | DRIVER | 200 | 403, 404, 409 |
| PATCH | `/api/assignments/{id}/cancel` | ASSOCIATION | 200 | 404, 409 |

`ADMIN` can do everything. The author of each action is read from the token and kept in the history.

## Rules

- Pickup: `SCHEDULED → ASSIGNED → IN_TRANSIT → DELIVERED`, or `CANCELLED` before the transport. Any other change is refused (409).
- Only the driver assigned to a pickup changes its status.
- A match reserves the kilograms in the Donation service. Cancelling it releases them.
- A driver must be available at the time of the pickup; their slot is booked, then released after the delivery.

## Links with the other services

| With | How | Why |
| --- | --- | --- |
| Donation | OpenFeign | read the offer, reserve and release the stock |
| Partner | OpenFeign | the association must be verified; governorate of the donor |
| Volunteer | OpenFeign | drivers near the pickup, book and release a slot |
| Donation | RabbitMQ `offer.published` (received) | propose the offer to the verified association of the same governorate with the best trust score |
| User | RabbitMQ `match.confirmed`, `driver.assigned` (sent) | notifications |
| Impact | RabbitMQ `delivery.completed` (sent) | statistics |

If a service does not answer, the operation is cancelled and the user gets **503** (`RemoteCall`). Events are first saved in `matching_outbox`, in the same transaction as the pickup, then sent by `OutboxPublisher`: none is lost when RabbitMQ is down.

## Run

With all the other services: see [RUN_GUIDE.md](../../RUN_GUIDE.md). From the IDE, start `MatchingApplication` after `docker compose up -d --wait postgres rabbitmq keycloak` in `Backend`. Tests: `.\mvnw.cmd test` (no database needed).

| Variable | Default |
| --- | --- |
| `SERVER_PORT` | `8082` |
| `DB_URL` | `jdbc:postgresql://localhost:5540/matching_db` |
| `DB_USER` / `DB_PASSWORD` | `foodrescue_matching` / `matching_local_dev` (local development only) |
| `EUREKA_SERVER_URL` | `http://localhost:8761/eureka/` |

A database created by an older version is upgraded by Flyway at the first start. To keep using it, set `DB_URL`, `DB_USER` and `DB_PASSWORD`.

The `local` profile adds `/api/local/**` (administrator only): it simulates associations and finds the nearest one with PostGIS.

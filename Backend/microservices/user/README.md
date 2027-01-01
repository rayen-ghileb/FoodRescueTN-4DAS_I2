# User & Notification Service

Profiles of the Keycloak users and their notifications. Port 8087, `USER-SERVICE` in Eureka.

| Method | Path | Role | Success | Errors |
| --- | --- | --- | --- | --- |
| POST | `/api/users` | any user | 201, creates my profile | 400, 409 |
| GET, PUT | `/api/users/me` | any user | 200 | 400, 404 |
| GET | `/api/users`, `/api/users/{id}` | ADMIN | 200 | 403, 404 |
| PUT, DELETE | `/api/users/{id}` | ADMIN | 200, 204 | 400, 403, 404 |
| PUT | `/api/users/{id}/partner` | ADMIN | 200 | 400, 404, 409 |
| GET | `/api/notifications` | any user | 200, mine only | – |
| PATCH | `/api/notifications/{id}/read` | any user | 200 | 404 |

- Passwords stay in Keycloak. The email and the role of a profile come from the token, so a user cannot choose them.
- An administrator links a donor or an association to its partner (Partner Registry id): that decides who receives its notifications.
- Notifications come from RabbitMQ (queue `notification.events`): `match.confirmed` for the association and the donor, `driver.assigned` for the driver. An event received twice creates one notification.

## Run

With all the other services: see [RUN_GUIDE.md](../../RUN_GUIDE.md). Alone, `.\mvnw.cmd spring-boot:run` uses an H2 file (`data/`). With `SPRING_PROFILES_ACTIVE=postgres` it uses the PostgreSQL of `Backend/docker-compose.yml`.

Tests: `.\mvnw.cmd test` (no database or broker needed).

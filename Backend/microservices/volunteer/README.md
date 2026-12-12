# FoodRescue TN - Volunteer Driver Service (MS5)

Spring Boot 3.3 - Java 17 - PostgreSQL - Flyway - OpenAPI

MS5 owns driver profiles, vehicles, availability windows, location history, and driver reviews. Matching & Pickup (MS2) owns pickups and delivery status; MS5 only supplies driver candidates and books/releases MS5-owned availability slots.

## Run locally

Start PostgreSQL and create the `foodrescue_volunteer` database and `foodrescue_volunteer` login role. Configure these environment variables in the IntelliJ run configuration:

| Variable | Default | Purpose |
| --- | --- | --- |
| `DB_URL` | `jdbc:postgresql://localhost:5432/foodrescue_volunteer` | PostgreSQL JDBC URL |
| `DB_USER` | `foodrescue_volunteer` | PostgreSQL login role |
| `DB_PASSWORD` | Required | PostgreSQL password; do not commit it |
| `KEYCLOAK_ISSUER_URI` | `http://localhost:8081/realms/foodrescue` | JWT issuer |
| `KEYCLOAK_JWK_SET_URI` | `http://localhost:8081/realms/foodrescue/protocol/openid-connect/certs` | JWT signing keys |
| `EUREKA_CLIENT_ENABLED` | `false` | Enable Eureka only when the registry is running |

Run the `VolunteerApplication` IntelliJ configuration, or from PowerShell:

```powershell
.\mvnw.cmd spring-boot:run
```

Flyway applies `V1__init_volunteer_schema.sql` at startup. The database role must be allowed to create the `btree_gist` extension used to prevent overlapping availability windows. If PostgreSQL denies that permission, a PostgreSQL administrator should run `CREATE EXTENSION IF NOT EXISTS btree_gist;` in `foodrescue_volunteer`.

The `local-testing` profile is the default when no profile is specified. It disables API authentication and role checks so endpoints can be called directly from Swagger. Swagger UI is at `http://localhost:8080/swagger-ui/index.html`; OpenAPI JSON is at `http://localhost:8080/v3/api-docs`.

Tests use the configured PostgreSQL database:

```powershell
.\mvnw.cmd test
```

## Test APIs in Swagger locally

No Swagger profile selection, authorization, accounts, or extra passwords are needed. Start the app normally with the IntelliJ `VolunteerApplication` configuration (keep your existing `DB_PASSWORD`), then open `http://localhost:8080/swagger-ui/index.html`. Local calls are unauthenticated and write to the real PostgreSQL database.

Try this sequence:

1. `POST /api/drivers` with `{"maxTravelKm":25}`. Expect `201 Created`; save the returned driver `id`. Local requests share one fixed test identity, so if the profile already exists, use `GET /api/drivers/me` instead.
2. `POST /api/drivers/me/vehicles` with `{"type":"VAN","capacityKg":100.00,"refrigerated":true,"active":true}`.
3. `POST /api/drivers/me/location` with `{"latitude":36.8065,"longitude":10.1815}`.
4. `PUT /api/drivers/me/availability` with an availability slot whose start is before now and end is in the future. Use ISO-8601 timestamps with an offset, for example `2026-11-29T18:25:00+01:00`; replace with current times.
5. `PATCH /api/admin/drivers/{driverId}/verification` with `{"verificationStatus":"VERIFIED"}`.
6. `GET /api/drivers/available?lat=36.8065&lng=10.1815`, then use a returned slot ID with `POST /api/drivers/availability/{slotId}/book` and `/release`.
7. `POST /api/drivers/{driverId}/reviews` with `{"pickupId":"550e8400-e29b-41d4-a716-446655440099","score":5,"comment":"Arrived on time"}`.

Invalid input returns `400`, duplicate profiles/overlapping availability/repeated reviews return `409`, and unknown IDs return `404`. Data persists in PostgreSQL after restarting the app. The local mode intentionally disables authentication and role checks: never expose it to a network or use it in a deployed environment. Deployments must explicitly activate a non-local profile (for example `production`) to use Keycloak JWT security.

## API access

Outside the default local-testing profile, Keycloak realm roles are read from `realm_access.roles` and mapped to Spring `ROLE_*` authorities. The JWT `sub` must be a UUID and is used as the external user ID; clients cannot choose the profile owner or review author in request bodies.

| Role | Access |
| --- | --- |
| `DRIVER` | Create/read/update own profile, manage own vehicles and availability, submit GPS locations |
| `ASSOCIATION`, `DONOR` | Submit driver reviews |
| `ADMIN` | List and manage MS5 driver profiles, verification, vehicles, and availability |
| `MS2` | Search driver candidates, read a driver profile, and book/release availability slots |

MS5 does not validate pickup ownership against MS2, call another service, store Keycloak credentials, or publish/consume RabbitMQ events.

## Routes

| Method | Route | Access | Purpose |
| --- | --- | --- | --- |
| `POST` | `/api/drivers` | `DRIVER` | Create profile for JWT subject |
| `GET`, `PUT` | `/api/drivers/me` | `DRIVER` | Read/update own profile |
| `GET` | `/api/drivers/{driverId}` | `ADMIN`, `MS2` | Read profile |
| `GET`, `POST` | `/api/drivers/me/vehicles` | `DRIVER` | List/add own vehicles |
| `PUT`, `DELETE` | `/api/drivers/me/vehicles/{vehicleId}` | `DRIVER` | Update/delete own vehicle |
| `GET`, `PUT` | `/api/drivers/me/availability` | `DRIVER` | Read/replace non-overlapping availability windows |
| `PUT` | `/api/drivers/{driverId}/availability` | `DRIVER` owning the profile | Replace own availability windows using the documented API contract |
| `POST`, `GET` | `/api/drivers/me/location` | `DRIVER` | Record GPS location/read latest location |
| `GET` | `/api/drivers/available?lat=&lng=` | `MS2`, `ADMIN` | Find verified, in-range drivers with an active vehicle, current free slot, and location |
| `POST` | `/api/drivers/availability/{slotId}/book` | `MS2`, `ADMIN` | Atomically book a free slot |
| `POST` | `/api/drivers/availability/{slotId}/release` | `MS2`, `ADMIN` | Release a booked slot |
| `POST`, `GET` | `/api/drivers/{driverId}/reviews` | `ASSOCIATION`, `DONOR`, `ADMIN` to submit | Submit/read driver reviews |
| `GET` | `/api/admin/drivers` | `ADMIN` | List drivers |
| `GET`, `PUT` | `/api/admin/drivers/{driverId}` | `ADMIN` | Read/edit driver profile |
| `PATCH` | `/api/admin/drivers/{driverId}/verification` | `ADMIN` | Set verification to `VERIFIED` or `REJECTED` |
| `GET`, `POST` | `/api/admin/drivers/{driverId}/vehicles` | `ADMIN` | List/add a driver's vehicles |
| `PUT`, `DELETE` | `/api/admin/drivers/{driverId}/vehicles/{vehicleId}` | `ADMIN` | Edit/delete a driver's vehicle |
| `GET`, `PUT` | `/api/admin/drivers/{driverId}/availability` | `ADMIN` | Read/replace a driver's availability |
| `GET` | `/api/admin/drivers/{driverId}/location` | `ADMIN` | Read latest location |

Profile creation example:

```json
{
  "maxTravelKm": 25
}
```

Availability replacement example:

```json
{
  "slots": [
    {
      "startsAt": "2026-12-01T10:00:00+01:00",
      "endsAt": "2026-12-01T12:00:00+01:00"
    }
  ]
}
```
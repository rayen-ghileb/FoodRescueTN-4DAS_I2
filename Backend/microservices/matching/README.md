# FoodRescue TN — Matching & Pickup microservice

Standalone implementation for the Matching & Pickup teammate. **Uses Spring Boot 4.1.2, Java 17, PostgreSQL/PostGIS, Spring Data JPA, Swagger UI (springdoc 3.2.0)**. Package: `foodrescuetn4das_i2.matching`.

## Implemented in this package

- Manual match creation, retrieval and cancellation before scheduling, with positive-quantity validation.
- Pickup scheduling (one pickup per match; future date required).
- Driver assignment, active assignment conflict checking, cancellation and reassignment.
- State machine: `SCHEDULED → ASSIGNED → IN_TRANSIT → DELIVERED`, or cancellation where permitted.
- Full pickup status history (who, old status, new status, date).
- Pickup listing, optionally filtered by actively assigned driver.
- Local-only association candidates and proximity matching using **PostGIS `ST_DistanceSphere`** (straight-line metres).
- Transactional **outbox records**, not yet RabbitMQ publication.
- OpenAPI JSON and **Swagger UI** for interactive testing.
- H2 automated tests for standalone lifecycle, invalid transitions and reassignment.

## Run locally using your existing PostgreSQL (port 5432)

1. In pgAdmin, create the database `matching_db`, then run **in matching_db**:

   ```sql
   CREATE EXTENSION IF NOT EXISTS postgis;
   SELECT PostGIS_Version();
   ```

   If `CREATE EXTENSION` reports PostGIS is not installed, install PostGIS for your PostgreSQL server or use Docker below.

2. Open a **CMD terminal** in `Backend\microservices\matching` and set your database password and demo profile in **that terminal only**:

   ```cmd
   set "DB_PASSWORD=YOUR_REAL_POSTGRES_PASSWORD"
   set "SPRING_PROFILES_ACTIVE=local"
   .\mvnw.cmd clean test
   .\mvnw.cmd spring-boot:run
   ```

   For PowerShell, replace the `set` commands with `$env:DB_PASSWORD='...'` and `$env:SPRING_PROFILES_ACTIVE='local'`.

3. Open **http://localhost:8082/swagger-ui.html**. API JSON: **http://localhost:8082/v3/api-docs**. If you don't see the Swagger page, make sure the server started, port 8082 isn't occupied and Maven resolved `springdoc-openapi-starter-webmvc-ui`.

**Never put a real database password into `application.properties` or commit it to GitHub.** IntelliJ: Run → Edit Configurations → Environment variables, set `DB_PASSWORD`, optionally `SPRING_PROFILES_ACTIVE=local`.

### Alternative: Docker PostgreSQL + PostGIS on port 5433

From the same folder in CMD:

```cmd
set "DB_PASSWORD=YOUR_LOCAL_DEMO_PASSWORD"
set "DB_URL=jdbc:postgresql://localhost:5433/matching_db"
set "SPRING_PROFILES_ACTIVE=local"
docker compose up -d
.\mvnw.cmd clean test
.\mvnw.cmd spring-boot:run
```

The `compose.yaml` exposes PostgreSQL **only on localhost:5433** to avoid clashing with an installed instance on port 5432. Check that the container initialized the PostGIS extension: `docker compose exec postgres psql -U postgres -d matching_db -c "CREATE EXTENSION IF NOT EXISTS postgis;"`.

## Swagger UI hands-on walkthrough

In Swagger click **Try it out → Execute** for each request, **in order**. Use `SPRING_PROFILES_ACTIVE=local` to show the three `/api/local/*` endpoints (the demo data is deliberately never exposed when the profile is inactive).

**A. Create simulated association** — `POST /api/local/candidates`

```json
{
  "id": "550e8400-e29b-41d4-a716-446655440001",
  "name": "Tunis Local Charity (demo)",
  "acceptedCategory": "VEGETABLES",
  "availableCapacityKg": 100,
  "latitude": 36.8065,
  "longitude": 10.1815,
  "verified": true
}
```

**B. Auto-match to closest suitable association** — `POST /api/local/matches/nearest`

```json
{
  "offerId": "550e8400-e29b-41d4-a716-446655440000",
  "category": "VEGETABLES",
  "quantityKg": 15,
  "latitude": 36.8100,
  "longitude": 10.1850,
  "maxDistanceMeters": 20000
}
```

Expected: HTTP **201**, including a generated `id`, selected `associationId` and `distanceM`. **Copy the generated match `id`.** The demo candidate's capacity reduces to 85 kg. This distance is straight-line, not road travel distance.

You can instead call the normal `POST /api/matches` using the `offerId`, `associationId`, and `quantityKg` fields; manual creation does not require PostGIS.

**C. Schedule pickup** — `POST /api/pickups` with a **future** date; replace `PASTE_MATCH_UUID` with the actual UUID.

```json
{
  "matchId": "PASTE_MATCH_UUID",
  "scheduledAt": "2035-01-01T15:00:00"
}
```

Expected: HTTP **201**, status `SCHEDULED`. **Copy pickup `id`.**

**D. Assign driver** — `POST /api/pickups/{id}/assign`, replace `{id}` with pickup UUID.

```json
{"driverId": "550e8400-e29b-41d4-a716-446655440002"}
```

Expected: HTTP **201**, assignment `ASSIGNED`; pickup becomes `ASSIGNED`.

**E. Start delivery** — `PATCH /api/pickups/{id}/status`

```json
{"status": "IN_TRANSIT"}
```

**F. Complete delivery** — Same PATCH request with:

```json
{"status": "DELIVERED"}
```

Expected: HTTP **200**, `deliveredAt` populated; the donation match becomes `FULFILLED` and the assignment becomes `COMPLETED`. GET `/api/pickups/{id}/history` should show four steps: `SCHEDULED`, `ASSIGNED`, `IN_TRANSIT`, `DELIVERED`.

### Negative cases to test

- `POST /api/matches` with `quantityKg: -2` → **400**.
- `GET /api/matches/{unknown-uuid}` → **404**.
- `POST /api/pickups` twice for the same match → **409**.
- Assign driver twice to same pickup → **409**.
- `SCHEDULED → DELIVERED` without assignment/transit → **409**.
- Cancelling a pending auto-match via `PATCH /api/matches/{id}/cancel` restores demo association capacity.
- After `DELIVERED`, attempt `IN_TRANSIT` → **409**.
- Local auto-match without a verified candidate within range → **404**.
- To test reassignment: on another pickup, assign driver, call `PATCH /api/assignments/{id}/cancel` with its **assignment ID**, then assign another driver. The pickup returns to `SCHEDULED`.

**Note:** `X-Actor-Id` is a local, **untrusted** header for audit simulation; later replace with Keycloak subject identity.

## What is intentionally NOT integrated

- No actual Donation Offer/Partner Registry/Driver REST calls, because URLs and shared contracts must be agreed with the teammates.
- No real Volunteer Driver availability confirmation. Driver IDs supplied in Swagger are **stubs**.
- No Keycloak authorization yet. This local API is not production-ready. Keep the service reachable only on localhost during testing.
- No RabbitMQ publisher yet. **`matching_outbox` is persisted inside the same transaction** for `MatchConfirmed`, `MatchCancelled`, `DriverAssigned`, `DeliveryCompleted`, and `PickupCancelled`. Add a reliable publisher later and mark events as published after broker confirmation.
- `local_association_candidates` is **only a local testing snapshot**, not a real Partner Registry database. Never treat those rows as authoritative after integration. To stop exposing its endpoints, remove the `local` Spring profile.
- `ddl-auto=update` is **development only**. Use Flyway/Liquibase and explicit migrations before shared deployment.

See `INTEGRATION_CONTRACT.md` for the specific teammate questions and final integration plan.

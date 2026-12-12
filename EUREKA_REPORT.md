# FoodRescue TN: Eureka implementation

Date: 4 December 2026. Branch: `feature/matching-pickup`.

## 1. Project and service

FoodRescue TN reduces food waste in Tunisia. Businesses offer surplus food, associations receive it, and volunteers deliver it. The wider design includes discounted surprise baskets, partner verification, notifications and impact statistics. These wider features are not all implemented yet.

Matching & Pickup currently creates donation matches, schedules one pickup per match, assigns drivers, records status history and completes deliveries. In the `local` profile, it can select a nearby eligible demo association using PostGIS. Offer, association and driver IDs are references; they are not yet validated with teammates' services.

Pickup lifecycle: `SCHEDULED -> ASSIGNED -> IN_TRANSIT -> DELIVERED`. Cancellation is allowed before transit; cancelling an assignment allows reassignment. A match starts `PENDING`, becomes `CONFIRMED` when scheduled, and `FULFILLED` when delivered.

## 2. Existing code explained

Package: `foodrescuetn4das_i2.matching`.

| Entity / table | Stores | Relationship |
| --- | --- | --- |
| `DonationMatch` / `donation_matches` | Offer ID, association ID, quantity, status, match date, optional distance | One match has at most one pickup |
| `Pickup` / `pickups` | Match, planned date, status, delivery date | Exactly one match; many assignment records |
| `DriverAssignment` / `driver_assignments` | Pickup, external driver ID, assignment date and status | Many assignments can belong to one pickup; service logic permits one active assignment |
| `PickupStatusHistory` / `pickup_status_history` | Old/new status, actor and time | Many history rows belong to one pickup |
| `LocalAssociationCandidate` / `local_association_candidates` | Demo charity, category, capacity, coordinates, verification | Local snapshot; match references its ID, not a JPA foreign key |
| `OutboxEvent` / `matching_outbox` | Event ID/type, aggregate ID, JSON payload, date, published flag | Event refers to a business record by ID |

Each entity has a Spring Data `JpaRepository`: `DonationMatchRepository`, `PickupRepository`, `DriverAssignmentRepository`, `PickupStatusHistoryRepository`, `LocalAssociationCandidateRepository`, and `OutboxEventRepository`. They provide database access. Custom queries find active assignments, filter pickups by driver, order history, lock pickups/candidates, and find the nearest suitable association.

`MatchingService` runs business operations in transactions, checks state transitions, updates capacity and records history. `DomainEventRecorder` saves outbox events in the same transaction. It does **not** send them to RabbitMQ.

### Controllers and actual REST APIs

| Controller | Routes | Purpose |
| --- | --- | --- |
| `MatchController` | `POST /api/matches`; `GET /api/matches/{id}`; `PATCH /api/matches/{id}/cancel` | Create, read, cancel a pending match |
| `PickupController` | `POST /api/pickups`; `GET /api/pickups/{id}`; `GET /api/pickups?driverId=...` | Schedule, read, list pickups |
| `PickupController` | `POST /api/pickups/{id}/assign`; `PATCH /api/pickups/{id}/status`; `GET /api/pickups/{id}/history` | Assign driver, change status, read audit history |
| `AssignmentController` | `PATCH /api/assignments/{id}/cancel` | Cancel assignment before transit |
| `LocalMatchingController` (local only) | `POST /api/local/candidates`; `GET /api/local/candidates`; `POST /api/local/matches/nearest` | Manage demo candidates and geographic matching |
| `TestController` | `GET /api/matching/hello` | Simple connectivity check |

Controllers validate input and return response DTOs. Expected errors include 400 for invalid input, 404 for absent records and 409 for conflicting workflow actions. `X-Actor-Id` remains an untrusted local audit header.

### PostgreSQL and PostGIS

PostgreSQL stores the six tables and supplies transactions and row locks. JPA currently uses `ddl-auto=update`; this existing development setting was preserved.

PostGIS adds geographic SQL functions. The native query builds points with `ST_MakePoint(longitude, latitude)`, sets WGS84/SRID 4326, and uses `ST_DistanceSphere` to filter and sort candidates by metres. Candidates must also be verified, accept the category and have sufficient capacity. Coordinates are existing numeric columns, not geometry columns. Java calculates the returned rounded distance with Haversine. Distances are straight-line, not road distances. H2 tests do not exercise this PostGIS SQL; the live test did.

## 3. Before this change

- Six service modules existed: donation, matching, partner, impact, volunteer and surprise.
- Matching already had Spring Boot 4.1.2, Java 17, JPA, PostgreSQL, springdoc 3.2.0, four H2 tests, the business APIs and a database-only Docker Compose file.
- Eureka, Actuator and Spring Cloud dependencies were absent from Matching.
- No implemented API Gateway, outbound business REST clients or RabbitMQ publisher/consumer existed. Those were target architecture items, not working integrations.
- `matching/README.md` was already modified and `matching/INTEGRATION_CONTRACT.md` was already untracked. Both were left untouched.

## 4. Changes and reasons

| Files added or modified | Reason |
| --- | --- |
| `Backend/eureka-server/pom.xml` | Independent registry; Eureka Server starter and compatible Cloud BOM |
| `Backend/eureka-server/src/main/java/foodrescuetn4das_i2/eureka/EurekaServerApplication.java` | Enables the registry with `@EnableEurekaServer` |
| `Backend/eureka-server/src/main/resources/application.properties` | `eureka-server`, port 8761, no self-registration or registry fetching |
| `Backend/eureka-server/.gitignore` | Excludes generated Maven output |
| `Backend/eureka-server/Dockerfile`, `.dockerignore` | Runs the packaged registry with Java 17; excludes unrelated build context |
| `Backend/microservices/matching/pom.xml` | Adds Eureka Client, Actuator and Cloud BOM 2025.1.5 |
| `Backend/microservices/matching/src/main/java/foodrescuetn4das_i2/matching/MatchingApplication.java` | Adds the professor's `@EnableDiscoveryClient` |
| `Backend/microservices/matching/src/main/resources/application.properties` | Registers/fetches Eureka, prefers IP, supplies Actuator links, exposes health/info/metrics, enables health reporting and useful non-secret info |
| `Backend/microservices/matching/src/main/resources/application-local.properties` | Detailed health only during local development |
| `Backend/microservices/matching/src/test/resources/application.properties` | Disables Eureka only for the existing isolated H2 tests |
| `Backend/microservices/matching/Dockerfile`, `.dockerignore` | Runs the packaged Matching service with Java 17 |
| `Backend/microservices/matching/compose.eureka.yaml` | Optional overlay connecting the existing database service, Eureka and Matching inside Docker |
| `Backend/microservices/matching/scripts/Test-Eureka.ps1` | Repeatable HTTP and PostGIS regression checks; creates unique demo records |
| `EUREKA_REPORT.md` | This explanation and reproducible test instructions |

The original database Compose file, database settings, Swagger paths, service name (`matching-pickup-service`), REST controllers, entities, repositories and business services were preserved. No teammates' code was changed. No commit, push or merge was made.

### Professor's methodology and compatibility

Read all 35 PDF pages and visually checked slides 16, 17 and 28-31. Followed their starter + annotation + properties approach. Slide 16 uses the example name `eureka`; this implementation uses `eureka-server` as explicitly requested. Slide 28 shows health details always; your local-only requirement takes precedence. Slide 25's optional disabling of self-preservation was deliberately not applied.

Spring Boot stays **4.1.2**. Spring Cloud **2025.1.5** belongs to the compatible 2025.1 train: Boot 4.1 support starts at 2025.1.2. Maven resolved Eureka **5.0.4** and Cloud LoadBalancer **5.0.5**. Compatibility verification remains enabled; builds and runtime startup passed. [Official Spring compatibility table](https://spring.io/projects/spring-cloud/).

The Eureka Client starter already includes `spring-cloud-starter-loadbalancer`; no duplicate dependency was added. There are no existing outbound business calls to convert. Adding fictional teammate API calls would change working business behavior, so that integration remains explicitly pending.

## 5. How the pieces work

```mermaid
flowchart LR
    Browser[Swagger / REST caller] --> Matching[Matching & Pickup :8082]
    Matching --> DB[(PostgreSQL + PostGIS)]
    Matching --> Outbox[(Transactional outbox)]
    Matching -->|register, heartbeat, fetch| Eureka[Eureka :8761]
    Actuator[Actuator health / info / metrics] --- Matching
    Actuator -->|health status through Eureka client| Eureka
    Frontend[Future frontend] -.-> Gateway[Future API Gateway + LoadBalancer]
    Gateway -.->|discover UP instances| Eureka
    Gateway -.->|direct business HTTP| Matching
    Matching -.->|future logical-name REST + LoadBalancer| Peers[Donation / Partner / Volunteer]
    Outbox -.-> Relay[Future publisher]
    Relay -.-> Rabbit[RabbitMQ]
    Rabbit -.-> Consumers[Future Impact / Notification consumers]
```

Solid arrows represent implemented parts; dotted arrows are future integrations. The outbox is a table in Matching's PostgreSQL database.

**Real tested scenario:** a match for 15 kg is created, a pickup is scheduled, a driver is assigned, and delivery is completed. PostgreSQL saves the state/history and `DeliveryCompleted` outbox record. Matching registers its name, IP and port with Eureka, and reports `UP` when healthy.

**When the Gateway exists:** its route can target `lb://matching-pickup-service`. LoadBalancer chooses an UP instance discovered through Eureka; the request goes directly to that instance. Likewise, a future load-balanced REST client can use a logical service name instead of an IP. A normal browser or ordinary HTTP client does not resolve Eureka names automatically.

Eureka is a **directory, not a proxy**. Gateway routes incoming HTTP, LoadBalancer selects instances, Actuator describes application health, and RabbitMQ delivers asynchronous events. Eureka does not replace RabbitMQ or publish the outbox. Docker's `eureka-server` hostname locates the registry through Docker DNS; that bootstrap address is separate from Eureka discovery of business services.

Defaults are preserved: heartbeat 30 seconds, lease 90 seconds, registry refresh 30 seconds, eviction checks about every 60 seconds, self-preservation enabled. Clean shutdown deregisters immediately; cached application lists/dashboard can lag. A crashed service may remain listed for minutes, especially during self-preservation. Eureka does not restart applications.

## 6. Exact start and test commands

Run these in PowerShell. Requirements: JDK 17, Docker Desktop, access to Maven Central, and free ports 8082/8761. Docker PostgreSQL uses 5433; installed PostgreSQL on 5432 is untouched. Maven Wrapper is reused from Matching, so no second wrapper is necessary.

The verified `foodrescue-eureka-check` Docker stack is left running for inspection. It uses a separate test volume and contains only the generated demo records. Before starting either alternative below, free its ports without deleting its database:

```powershell
docker stop foodrescue-eureka-check-matching-1 foodrescue-eureka-check-eureka-server-1 foodrescue-eureka-check-postgres-1
```

For a quick restart of just Matching in that existing test stack, use `docker restart foodrescue-eureka-check-matching-1`; Docker retains its configured test credential. The fresh `foodrescue-eureka-demo` instructions below use your own password and a separate volume.

### Build

```powershell
Set-Location 'D:\Distribution-Web-Proj\FoodRescueTN-4DAS_I2\Backend\microservices\matching'
.\mvnw.cmd -B clean verify
.\mvnw.cmd -B -f ..\..\eureka-server\pom.xml clean verify
.\mvnw.cmd -B dependency:tree '-Dincludes=org.springframework.cloud:*'
```

### Local Java execution

Terminal 1, from Matching's directory:

```powershell
java -jar ..\..\eureka-server\target\eureka-server-0.0.1-SNAPSHOT.jar
```

Terminal 2, same directory, using an existing `matching_db` with PostGIS:

```powershell
$secret = Read-Host 'PostgreSQL password' -AsSecureString
$env:DB_PASSWORD = [Net.NetworkCredential]::new('', $secret).Password
$env:SPRING_PROFILES_ACTIVE = 'local'
# Default DB_URL is jdbc:postgresql://localhost:5432/matching_db
java -jar .\target\matching-0.0.1-SNAPSHOT.jar
```

In `matching_db`, if needed: `CREATE EXTENSION IF NOT EXISTS postgis;`. Alternatively start only the existing database Compose service and set `$env:DB_URL='jdbc:postgresql://localhost:5433/matching_db'`. Host execution uses Eureka at `http://localhost:8761/eureka/`; `EUREKA_SERVER_URL` can override this.

### Entire local demo in Docker

From Matching's directory, after building both jars:

```powershell
$secret = Read-Host 'Password for the demo database' -AsSecureString
$env:DB_PASSWORD = [Net.NetworkCredential]::new('', $secret).Password
$env:SPRING_PROFILES_ACTIVE = 'local'
docker compose -p foodrescue-eureka-demo -f compose.yaml -f compose.eureka.yaml up -d --build
docker compose -p foodrescue-eureka-demo -f compose.yaml -f compose.eureka.yaml ps
docker compose -p foodrescue-eureka-demo -f compose.yaml -f compose.eureka.yaml exec postgres psql -U postgres -d matching_db -c 'SELECT PostGIS_Version();'
```

Reuse the same password when reusing a database volume. The overlay defaults to the local profile and binds published ports to localhost. It uses `postgres:5432` and `eureka-server:8761` inside Docker. Jars are built on the host before image creation. Registration retries normally if Eureka is still starting.

### HTTP checks

```powershell
Invoke-RestMethod http://localhost:8082/actuator/health
Invoke-RestMethod http://localhost:8082/actuator/info
Invoke-RestMethod http://localhost:8082/actuator/metrics
Invoke-RestMethod http://localhost:8082/actuator/metrics/jvm.memory.used
Invoke-RestMethod http://localhost:8082/v3/api-docs
Invoke-RestMethod http://localhost:8082/api/matching/hello
Invoke-RestMethod http://localhost:8761/eureka/apps/MATCHING-PICKUP-SERVICE -Headers @{Accept='application/json'}
.\scripts\Test-Eureka.ps1
# Equivalent faster loopback spelling if localhost IPv6 fallback is slow:
.\scripts\Test-Eureka.ps1 -BaseUrl http://127.0.0.1:8082 -EurekaUrl http://127.0.0.1:8761
```

Open [Eureka dashboard](http://localhost:8761) and [Swagger](http://localhost:8082/swagger-ui.html). The script needs the local profile and creates persistent demo records; use a development database. In Docker, Eureka's instance links contain container IPs for other containers; use the published localhost URLs from Windows.

### Clean deregistration and restart

```powershell
$registry = Invoke-RestMethod http://localhost:8761/eureka/apps/MATCHING-PICKUP-SERVICE -Headers @{Accept='application/json'}
$instanceId = @($registry.application.instance)[0].instanceId
docker compose -p foodrescue-eureka-demo -f compose.yaml -f compose.eureka.yaml stop matching
# Expected HTTP 404 for the removed instance:
Invoke-RestMethod ('http://localhost:8761/eureka/apps/MATCHING-PICKUP-SERVICE/' + [uri]::EscapeDataString($instanceId)) -Headers @{Accept='application/json'}
docker compose -p foodrescue-eureka-demo -f compose.yaml -f compose.eureka.yaml start matching
# Allow normal registration/cache refresh, then query the registry again.
```

For local Java, Ctrl+C performs clean shutdown. A forced process kill is different and can leave a stale lease. Stop the Docker demo without deleting its database using `docker compose -p foodrescue-eureka-demo -f compose.yaml -f compose.eureka.yaml down`.

## 7. Actual validation results

Testing used a separate Docker project, `foodrescue-eureka-check`, its own PostgreSQL volume and a generated password that was never printed or written to source files. Existing PostgreSQL on 5432 and unrelated containers were not modified.

| Check | Observed result |
| --- | --- |
| Baseline Matching tests | 4 passed, 0 failed |
| Matching `clean verify` after changes | BUILD SUCCESS; 4 passed, 0 failed |
| Eureka `clean verify` | BUILD SUCCESS; no server unit tests; real runtime tested below |
| Docker configuration and both images | Valid configuration; both images built and applications started |
| Version compatibility | Boot 4.1.2 + Cloud 2025.1.5 started with checks enabled |
| Registry and dashboard | `MATCHING-PICKUP-SERVICE` shown UP; correct Actuator URLs; 30/90-second lease defaults verified |
| HTTP smoke script | 58 checks passed |
| Actuator | health/info/metrics/JVM metric HTTP 200; PostgreSQL UP; env and beans HTTP 404 |
| Swagger | Swagger HTML and OpenAPI JSON HTTP 200; existing routes present |
| Business regression | Match, pickup, assignment, delivery, history, filtering, cancellation and reassignment passed; invalid input/state/ID returned 400/409/404 |
| Real PostGIS | Version 3.7; nearby eligible candidate selected; capacity 100 -> 85 -> 100 after cancellation |
| Outbox persistence | After two successful smoke runs: 16 unpublished rows (4 MatchConfirmed, 6 DriverAssigned, 2 DeliveryCompleted, 2 PickupCancelled, 2 MatchCancelled) |
| Clean deregistration | Client logged deregister HTTP 200; exact instance lookup returned 404 |
| Non-local profile | Health UP without component details; local candidate endpoint HTTP 404 |
| Local Windows execution | Java 17 packaged jar started against PostGIS on 5433; default localhost Eureka URL registered UP; health, Swagger and reads of both persisted pickups passed |
| Re-registration | Matching reappeared UP after restart using the normal cache intervals |
| Database health propagation | Stopping only the test database made Eureka report DOWN and health return HTTP 503; restarting PostgreSQL restored Eureka UP |

An initial smoke-script assertion failed because PowerShell 7 returned Actuator vendor JSON as bytes. The script now decodes UTF-8 before parsing, and the complete rerun passed. A registry lookup immediately after restart briefly returned 404 while its normal cache refreshed; defaults were retained.

Actuator can also briefly report DOWN during startup while the discovery cache initializes. The smoke script waits for both registry UP and health UP before testing; no health indicator or timing default was disabled to hide this startup interval.

The database outage test used the existing connection-pool timeout (30 seconds), so health status changes were not instantaneous. Expected database connection errors occurred during that deliberate outage; the database and service recovered.

Build and smoke logs are retained locally under `Backend/microservices/matching/target/eureka-validation/`; the server build log is `Backend/eureka-server/target/build.log`. These generated outputs are excluded from Git and removed by a future Maven clean.

The temporary Windows terminal interrupt ended its process before full deregistration completed; its remaining DOWN test entry was explicitly removed. The automatic clean-deregistration result above comes from the Docker SIGTERM test, which completed its shutdown hook. The final Docker demo was restored with one UP instance and the local profile.

Swagger was verified by HTTP responses and OpenAPI contents, not a manual browser interaction. Crash/lease-expiry eviction and multi-instance balancing were not tested. Teammates' whole services were not built or started because they were outside the modified scope and no live integration exists.

## 8. Completed and remaining

Completed: simple Eureka server, Matching registration, Actuator, compatible versions, Docker/local configuration, reproducible smoke checks, and preservation of existing business behavior.

Remaining team integration: implement/register the Gateway and peer services; agree on REST/auth contracts and connect real offer, association and driver calls using logical names; implement the RabbitMQ outbox publisher/consumers. These are absent implementations, not missing credentials that prevented this Eureka work. The existing integration contract already describes them. No fake calls or RabbitMQ delivery claims were added.

## 9. One-minute presentation

"FoodRescue TN connects surplus food donors with associations and volunteer drivers. My Matching and Pickup service creates matches, schedules pickups, assigns drivers and tracks delivery. PostgreSQL stores the workflow, and PostGIS finds nearby suitable associations in the local demo. I added a Eureka Server on port 8761. My service keeps its name, matching-pickup-service, and registers its address automatically. It sends heartbeats, so future clients can discover it without hard-coded business-service IP addresses. Actuator exposes health, information and metrics, and reports health to Eureka. I kept Spring Boot 4.1.2 and used a compatible Spring Cloud release. The builds, existing tests and 58 HTTP checks passed, including PostGIS and the pickup workflow. The Gateway and real RabbitMQ publisher are still future team integrations; current events are safely stored in the outbox."

## 10. Ten likely questions

1. **Why Eureka?** To find changing service addresses by logical name.
2. **Is Eureka a Gateway?** No. It stores addresses; a Gateway forwards requests.
3. **What registers Matching?** The Eureka Client starter, configuration and discovery annotation shown in class.
4. **What does LoadBalancer do?** Chooses an available instance from discovered services.
5. **What is the heartbeat?** A lease renewal every 30 seconds by default.
6. **What happens on shutdown or crash?** Clean shutdown deregisters; a crash waits for expiry/eviction and may be retained by self-preservation.
7. **Why self-preservation?** A network outage should not make Eureka delete many potentially healthy services.
8. **Why Actuator health checking?** A running process can have a failed database; health reports that failure to Eureka.
9. **Why PostgreSQL plus PostGIS?** PostgreSQL stores transactions; PostGIS calculates geographic distances for nearby matching.
10. **Does Eureka replace RabbitMQ?** No. Discovery locates HTTP services; RabbitMQ transports asynchronous events. The outbox publisher remains to be implemented.

## 11. Restart follow-up: 10 December 2026

After reopening IntelliJ, Matching was running on 8082 and PostgreSQL on 5432,
but no process was listening on Eureka's port 8761. Docker Desktop was stopped;
the previous Docker demo was therefore not serving the registry. Running
`MatchingApplication` alone does not launch the independent Eureka Server.

Added `Backend/eureka-server/start.cmd` and its `README.md` for repeatable local
startup. From the repository root run `.\Backend\eureka-server\start.cmd`, keep
that terminal open, then run Matching in IntelliJ. Alternatively import the
server POM in IntelliJ and run `EurekaServerApplication` separately. This local
registry does not need Docker or a database. Existing business configuration
was preserved.

Verified the new launcher starts Eureka on 8761. The already-running IntelliJ
Matching process re-registered automatically as UP without restarting it.
The Eureka dashboard returned HTTP 200, Matching health returned UP, and
`/api/matching/hello` returned HTTP 200. No business code changed, so the full
business test suite was not repeated. Eureka was left running locally in the
background; the old Docker demo remains stopped.

## References

- Professor: `C:/Users/user/Desktop/Chapter4_Service_Discovery_Eureka.pdf`, slides 16-17, 21-25 and 28-31.
- [Spring Cloud compatibility](https://spring.io/projects/spring-cloud/).
- [Spring Cloud Netflix registration and health checks](https://docs.spring.io/spring-cloud-netflix/reference/spring-cloud-netflix.html).
- Repository code and actual command/HTTP results described above are the evidence for project-specific statements.

## Update: 11 December 2026 — shared Gateway and team discovery

The current shared Gateway is `Backend/gateway`; the older `Backend/api-gateway` is preserved. Three Matching replicas (8082/8182/8282) and Gateway 8090 were verified UP on the team Eureka at `http://192.168.1.228:8761/eureka/`, advertising this computer's current Wi-Fi address `192.168.1.134`.

Local and team 30-request Round Robin tests passed (10 requests per replica). Controlled failover passed after cache convergence (15 per remaining replica), followed by recovery (10 each). Temporary 503 responses during removal are documented, not hidden. All four monitoring targets and the provisioned Grafana dashboard were verified.

For current commands, changes, exact runtime evidence and remaining teammate blockers, use [GATEWAY_REPORT.md](GATEWAY_REPORT.md) and [Gateway README](Backend/gateway/README.md). The older sections above retain their original test date and scope. Running only `MatchingApplication` does not start Eureka/Gateway; use the orchestration scripts after reopening the project.

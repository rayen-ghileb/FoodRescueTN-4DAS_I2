# FoodRescue TN: shared Gateway and replica report

Validated 11 December 2026 on `feature/matching-pickup`. No commit, push, merge, branch switch, database deletion or colleague business-code change was performed.

## Current result

The active implementation is **Backend/gateway**, based on the colleague's imported Gateway. The old **Backend/api-gateway** folder remains preserved.

After the user joined the team Wi-Fi, the running Gateway and three Matching replicas were switched to **http://192.168.1.228:8761/eureka/**. The shared registry confirmed all four UP at **192.168.1.134**: Gateway 8090 and Matching 8082/8182/8282. Team Gateway: **http://192.168.1.134:8090/swagger-ui.html**. This IP can change after reconnecting Wi-Fi.

Local and team demonstrations both balanced 30 sequential hello requests equally. Remote services remain partly unavailable; their failures are listed below, not counted as successful integration.

## Why 503 happened

Running `MatchingApplication` alone in IntelliJ does not start Eureka or Gateway. The earlier IntelliJ environment pointed Matching to the shared registry while the Gateway used local Eureka. The local registry therefore had no Matching instance for `lb://MATCHING-PICKUP-SERVICE`. Reopening the IDE also does not restore the separate server process.

The scripts now explicitly select one registry for all clients, use unique instance IDs, advertise a reachable address and wait for startup/discovery. No Matching IP is hardcoded in Gateway routes. Oracle XML DB already occupied port 8080 and returned a Basic-auth response; it was left untouched. Gateway stays on 8090.

Normal discovery caches also cause a delay after registration or removal. An early startup test saw only two replicas (15/15), and an early team test saw one (30/0/0). Those were not accepted as three-instance passes. Startup orchestration now waits until all three are observed.

## What existed and what changed

| Area | Before | Final change and reason |
|---|---|---|
| Gateway foundation | Imported Boot 4.1.2, Cloud 2025.1.4, WebFlux, Eureka, LoadBalancer, Actuator, Prometheus, Springdoc 3.2.0 | Reused; no new Gateway project or Boot upgrade |
| Routing | Imported route definitions needed audit | Seven service groups verified against their own branches; configurable IDs, Partner hello alias, exact User hello; no discovery-generated/internal routes |
| Central Swagger | Imported UI/configuration and docs forwarding | Seven selectable `/docs/*` definitions; rewrite top-level and operation/path servers to `/`; alias Partner hello; remove Matching local simulation paths; preserve errors and security schemes |
| Failure handling | A stale unreachable instance could produce 500 | Connection/DNS failures become 503; downstream application statuses remain unchanged; no write retries |
| CORS | Needed shared Angular setup | Configurable exact frontend origin, methods and headers; diagnostic header exposed |
| Matching | Existing business code, Eureka, Actuator, metrics, PostgreSQL/PostGIS | Retained configurable ports/schema mode/IP/unique ID; restricted imported diagnostic filter to `demo` profile; original hello body unchanged |
| Startup | Independent IDE launches and stale environment settings | PID-tracked local/team scripts; schema readiness before replicas; direct JVM executable avoids Oracle launcher-child PID mismatch |
| Shutdown | No safe demo process ownership | PID/start-time/JAR identity checks; stop only owned process and explicitly cancel its Eureka lease |
| Monitoring | Existing Prometheus/Grafana and dashboard | Four targets; preserved dashboard UID/original panels, expanded per-instance queries and added distribution/status/average-latency panels |
| Tests/docs | No shared-Gateway regression suite | Eight integration tests, runtime scripts, saved measurements, branch audit and updated README |

Compatibility was checked against the [Spring Cloud support matrix](https://github.com/spring-cloud/spring-cloud-release/wiki/Supported-Versions) and [Springdoc matrix](https://springdoc.org/#what-is-the-compatibility-matrix-of-springdoc-openapi-with-spring-boot). Existing Boot 4.1.2 / Cloud 2025.1.4 / Springdoc 3.2.0 were retained. Builds passed with compatibility checks enabled. Spring Cloud documents [RoundRobinLoadBalancer as the default](https://docs.spring.io/spring-cloud-commons/reference/spring-cloud-commons/loadbalancer.html); no custom algorithm was introduced.

Eureka heartbeat, lease expiration and self-preservation defaults were not changed. No authentication was disabled. Keycloak enforcement was not fabricated; preserving a bearer header or Swagger scheme does not validate a token.

## How it works in this project

FoodRescue TN connects surplus-food donors, associations and volunteer drivers. Matching creates matches, schedules pickups, assigns drivers and tracks delivery history. PostgreSQL stores these records and transactional outbox events. PostGIS supports geographic distance queries in the local simulation feature.

Example: Angular requests `GET /api/pickups` from Gateway 8090. Gateway looks up `MATCHING-PICKUP-SERVICE` in Eureka, chooses a replica with Round Robin and forwards the request. That replica reads the common PostgreSQL database and returns the response. Swagger uses exactly the same Gateway origin. Actuator exposes health/metrics; Prometheus scrapes them; Grafana displays the results.

RabbitMQ is separate asynchronous messaging infrastructure. This Matching code currently records outbox rows but has no RabbitMQ publisher or existing outgoing inter-service REST client to migrate. No broker communication was replaced by Eureka. Future REST clients should resolve logical names with LoadBalancer; future publishers must coordinate outbox ownership across replicas.

```mermaid
flowchart LR
  UI[Angular / central Swagger] --> G[Gateway 8090]
  G -. registry lookup .-> E[Eureka 8761]
  M1[Matching 8082] -. register / heartbeat .-> E
  M2[Matching 8182] -. register / heartbeat .-> E
  M3[Matching 8282] -. register / heartbeat .-> E
  G --> M1 & M2 & M3
  G --> T[Donation / Partner / Impact / Volunteer / Surprise / User]
  M1 & M2 & M3 --> DB[(PostgreSQL / PostGIS / outbox)]
  G & M1 & M2 & M3 --> P[Prometheus 9090]
  P --> F[Grafana 3000]
```

For the six entities, relationships, repositories, controllers and lifecycle, see [EUREKA_REPORT.md](EUREKA_REPORT.md). For every confirmed service endpoint, source versions and fetched commit IDs, see [BRANCH_AUDIT.md](Backend/gateway/BRANCH_AUDIT.md).

## Actual build and runtime results

| Test | Observed result |
|---|---|
| Shared Gateway Maven verify | BUILD SUCCESS; 8 tests, 0 failures/errors |
| Matching Maven verify | BUILD SUCCESS; 4 existing tests, 0 failures/errors: context, full lifecycle/history, invalid transition, reassignment after cancellation |
| Eureka Maven verify | BUILD SUCCESS; no server test suite is claimed |
| Matching shared registry | Three UP instances with unique `matching-pickup-service:192.168.1.134:<port>` IDs |
| Gateway shared registry | `gateway:192.168.1.134:8090`, UP |
| Direct replicas | Each of 8082/8182/8282: health, info, metrics and Swagger HTTP 200 after startup |
| Gateway business reads | hello 200; pickup list 200; missing match 404; invalid pickup UUID 400 |
| Gateway Actuator | health/info/metrics/prometheus 200 |
| Internal paths | `/api/local/state`, `/actuator/env`, `/actuator/gateway/routes`, generic `/hello`: 404 |
| Central docs | Matching JSON 200, server `/`, seven Swagger selections, UI 200 |
| Browser Try it out | Actual click executed `http://localhost:8090/api/matching/hello`; HTTP 200; body `hello im matching and pickup service`; instance header returned |
| PostGIS read-only SQL | PostGIS 3.7 present; ST_DistanceSphere test returned 899.58709157 meters; no rows written |
| Monitoring | promtool valid; Docker container reached Gateway; all four targets UP; all 12 panel queries accepted by Prometheus |
| Grafana | Existing dashboard `foodrescue-overview` provisioned, 12 panels; datasource health OK |
| Windows PowerShell | Team 30-request test passed in Windows PowerShell; all scripts parse |

Gateway integration tests use real local HTTP fixtures plus discovery-client test configuration. They verify forwarded methods/bodies/query/auth/actor headers, preserved 422/401 responses, missing/unreachable service 503, route isolation, CORS, docs aliases/security/server rewriting and UI/Actuator. Fixtures are test-only; they do not prove teammates' business implementations work.

An endpoint sweep overlapped the deliberate local-to-team restart and returned transport failures. It was repeated after readiness: all 12 direct replica endpoint checks passed. No transient or failed run is represented as a pass.

## Measured Round Robin and failover

| Stable run | Requests | Success / failure | 8082 | 8182 | 8282 |
|---|---:|---:|---:|---:|---:|
| Local baseline | 30 | 30 / 0 | 10 (33.33%) | 10 (33.33%) | 10 (33.33%) |
| Local after stopping 8182 and cache convergence | 30 | 30 / 0 | 15 (50%) | 0 | 15 (50%) |
| Local recovery | 30 | 30 / 0 | 10 (33.33%) | 10 (33.33%) | 10 (33.33%) |
| Team registry | 30 | 30 / 0 | 10 (33.33%) | 10 (33.33%) | 10 (33.33%) |

Each stable run passed both cyclic sequence and balanced-count checks. Exact request order is saved in [validation JSON](Backend/gateway/validation/). The first chosen instance can vary; the cycle is what matters.

Transient failures were real: immediately after stopping 8182, **4 of 12** requests returned 503. During the subsequent 147 convergence probes, **46** more returned 503. After convergence, the two-instance batch had no errors. Recovery used 84 probes with **0** errors before the final three-instance batch. Probe counts are not added to the isolated 30-request distributions. Convergence took roughly 2.5 minutes on removal and 1.4 minutes on recovery in this run; no zero-downtime guarantee is claimed.

This was controlled deregistration: Windows Stop-Process terminates the owned JVM, then the script explicitly DELETEs only that instance's Eureka lease. It does not claim that a crashed instance is instantly evicted or that a normal JVM shutdown hook ran. A hard crash without cancellation may remain visible longer under default leases/self-preservation. Read requests were used; no automatic retry of writes was added.

Prometheus counters include direct calls, readiness probes and other browsing, and reset when JVMs restart. Therefore dashboard percentages need not equal the isolated test's 33.33% at every moment. Inactive traffic can produce NaN latency/rates. Three HikariCP pool series are expected; Gateway has no database pool.

## Remote integration blockers

All seven route groups were exercised through the team Gateway:

| Service | Business read / document | What remains |
|---|---|---|
| Matching | 200 / 200 | Local and team discovery/routing complete |
| Donation | 404 / 404 | Registry advertises `192.168.1.228:8761`, which serves the Eureka dashboard (root 200). Owner must run/register the real Donation service on its correct port and resolve duplicate application-name/server settings |
| Partner | 503 / 503 | Advertises `192.168.64.1:8083`; owner must supply a reachable Wi-Fi address and verify service/firewall |
| Impact | 503 / 503 | Advertises `192.168.106.1:8082`; owner must correct reachability and confirm runtime port |
| Volunteer | 503 / 503 | Advertises `192.168.146.1:8456`; owner must correct reachability and confirm runtime port |
| Surprise | 503 / 503 | Initially present at `192.168.1.135:8086`, later absent from the shared registry during testing; owner must start/register it |
| User | 503 / 503 | Advertises `192.168.106.1:8081`; owner must correct reachability and confirm runtime port |

The team-wide Test-Gateway run intentionally fails on Donation's unexpected 404; it is not an all-services pass. Other documents are not invented. Owners must confirm API/docs/auth requirements and enable Actuator/Prometheus as needed. Proposed ports 8084/8085/8087 were not enforced in colleagues' modules. LAN calls from this computer succeeded; a request originating on a colleague's computer was not available to test, so inbound Windows firewall reachability from another PC still needs their check.

## Replicas and shared data

All replicas use the same inherited DB_URL/DB_USER/DB_PASSWORD and existing database. The first uses existing `ddl-auto=update`; after health readiness, replicas two and three use `validate`. No create-drop, data deletion or concurrent schema initialization was used.

MatchingService already uses transactions, pickup/candidate pessimistic locks and a unique pickup-to-match relationship. There are no scheduled jobs in the inspected Matching code. These protections do not prove every concurrent write is safe: pending-match cancellation versus scheduling and simultaneous cross-driver assignments still need business-level concurrency tests/constraints. The demo uses read-only production-database calls; existing lifecycle tests run on their isolated test database. A future outbox publisher must avoid duplicate work across replicas.

## Commands

Run from `D:\Distribution-Web-Proj\FoodRescueTN-4DAS_I2`. Keep the existing database secret in the shell or ignored Matching `.env.local`; it is not embedded in scripts, reports or command arguments.

```powershell
# Build and start local demonstration after reopening the project
.\Backend\gateway\scripts\Stop-Demo.ps1
.\Backend\gateway\scripts\Start-LocalDemo.ps1
.\Backend\gateway\scripts\Test-Gateway.ps1
.\Backend\gateway\scripts\Test-RoundRobin.ps1
.\Backend\gateway\scripts\Test-Failover.ps1
.\Backend\gateway\scripts\Test-Monitoring.ps1

# Switch to the shared team registry (verify today's Wi-Fi address first)
Get-NetIPAddress -AddressFamily IPv4
.\Backend\gateway\scripts\Start-TeamDemo.ps1 -ServiceIp 192.168.1.134 -EurekaUrl http://192.168.1.228:8761/eureka/
.\Backend\gateway\scripts\Check-Discovery.ps1 -EurekaUrl http://192.168.1.228:8761/eureka/
.\Backend\gateway\scripts\Test-RoundRobin.ps1
.\Backend\gateway\scripts\Test-Gateway.ps1 -BaseUrl http://192.168.1.134:8090

# Stop only script-owned Java services; reused external Eureka stays running
.\Backend\gateway\scripts\Stop-Demo.ps1
# Optional explicit shutdown of existing monitoring containers (keeps volumes)
docker compose -f Backend/monitoring/compose.yaml stop
```

The team script reuses another registered team Gateway if one exists instead of starting a duplicate. To run only Matching intentionally, add `-MatchingOnly`. Team mode explicitly allows LAN Gateway binding; local mode defaults to loopback. No public forwarding or firewall change was made. Monitor UI ports remain localhost-only. Docker Gateway deployment requires `GATEWAY_BIND_ADDRESS=0.0.0.0` inside the container and correctly reachable advertised/registry addresses; the Gateway Docker image was not rebuilt in this task.

Individual builds, using the existing wrapper (Eureka has no separate wrapper):

```powershell
.\Backend\gateway\mvnw.cmd -B -f Backend/eureka-server/pom.xml verify
.\Backend\gateway\mvnw.cmd -B -f Backend/microservices/matching/pom.xml verify
.\Backend\gateway\mvnw.cmd -B -f Backend/gateway/pom.xml verify
```

## Files changed or added

- `Backend/gateway/pom.xml`: test dependency; existing runtime dependencies retained.
- `Backend/gateway/src/main/resources/application.yml`: routes, IDs, CORS, registration, Actuator/metrics and seven Swagger definitions.
- `Backend/gateway/src/main/java/foodrescuetn4das_i2/gateway/OpenApiGatewayRoutes.java`: documents through discovery with safe server/alias rewriting.
- `Backend/gateway/src/main/java/foodrescuetn4das_i2/gateway/UpstreamConnectionFilter.java`: connection-failure 503 handling.
- `Backend/gateway/src/test/java/foodrescuetn4das_i2/gateway/GatewayRoutingTests.java`: eight regression tests.
- `Backend/gateway/scripts/`: Common, Start-Service, Start-LocalDemo, Start-TeamDemo, Start-Monitoring, Stop-Demo, Check-Discovery, Test-Gateway, Test-RoundRobin, Test-Failover, Test-Monitoring.
- `Backend/gateway/README.md`, `BRANCH_AUDIT.md`, `validation/*.json`: usage, audited contracts and measured results.
- `Backend/microservices/matching/src/main/java/foodrescuetn4das_i2/matching/config/MatchingInstanceHeaderFilter.java`: development-profile restriction.
- `Backend/microservices/matching/src/main/resources/application.properties`: existing uncommitted replica settings retained; local default registry, configurable ports/schema/IP/IDs are required for the demo.
- `Backend/monitoring/prometheus/targets/matching.yml`, `gateway.yml`: four targets.
- `Backend/monitoring/grafana/dashboards/foodrescue-overview.json`: 12-panel dashboard.
- `Backend/monitoring/README.md`, `GATEWAY_REPORT.md`, `EUREKA_REPORT.md`: documentation and dated current-status update.

The entire imported Gateway folder is currently untracked, so Git will show its original wrapper, Dockerfile and application class as new too; these were reused, not created as a second service. Existing `.idea` edits, Matching README/business code, older Gateway, previous Docker/Eureka helper files and unrelated `tatus` file were preserved. Logs/JARs/PID records and `.env.local` are ignored. The earlier Eureka report remains available with its dated results.

## Selective Git commands — not executed

Review existing changes first. These commands stage only this integration, excluding the older Gateway, IDE files and unrelated work. Review configuration hunks because the Matching properties file already contained user changes.

```powershell
git status --short
git branch --show-current
git diff -- Backend/microservices/matching/src/main/resources/application.properties
git add -- Backend/gateway Backend/microservices/matching/src/main/java/foodrescuetn4das_i2/matching/config/MatchingInstanceHeaderFilter.java Backend/monitoring/prometheus/targets/matching.yml Backend/monitoring/prometheus/targets/gateway.yml Backend/monitoring/grafana/dashboards/foodrescue-overview.json Backend/monitoring/README.md GATEWAY_REPORT.md
git add -p -- Backend/microservices/matching/src/main/resources/application.properties
git diff --cached --check
git diff --cached --stat
git diff --cached
# Only after reviewing and deciding to publish:
git commit -m "Integrate shared Gateway, Swagger and Matching replica demo"
git push origin HEAD:feature/matching-pickup
```

## One-minute presentation

FoodRescue TN helps donors give surplus food to associations through volunteers. My Matching service creates matches, schedules pickups and tracks deliveries in PostgreSQL. We use Eureka as a directory: each service registers its address and sends heartbeats. Clients call one Gateway on port 8090. The Gateway discovers services by name and uses Spring Cloud's default Round Robin. I ran three Matching replicas against the same database. Thirty requests reached each replica ten times. After stopping one replica and waiting for discovery caches, the remaining two received fifteen requests each; restarting it restored the three-way split. Swagger now shows seven services through one interface. Actuator, Prometheus and Grafana show health and traffic. My service works locally and on the shared registry; teammates must correct the remaining advertised addresses and Donation's port.

## Ten likely questions

1. **Does opening IntelliJ start Eureka?** No. Eureka is a separate application; use the startup script.
2. **Does Eureka forward requests?** No. It supplies addresses; Gateway forwards requests.
3. **Why use lb://?** It resolves a logical service name and chooses an instance.
4. **Did you write Round Robin?** No. It is Spring Cloud LoadBalancer's default.
5. **Why three unique IDs?** Eureka must distinguish the three ports under the same service name.
6. **Why temporary 503 responses after a stop?** Clients can still cache the removed address; there are no automatic write retries.
7. **Does an UP entry prove the network works?** No. A wrong advertised IP can still be registered UP.
8. **Why does Swagger use server /?** The browser keeps requests on the Gateway origin.
9. **Do replicas have separate databases?** No. They share PostgreSQL; first initializes, others validate. Concurrent writes still need care.
10. **Does Eureka replace RabbitMQ or Keycloak?** No. Discovery, messaging and authentication solve different problems.

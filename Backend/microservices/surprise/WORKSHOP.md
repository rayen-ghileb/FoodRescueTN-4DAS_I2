# Eureka and Actuator: FoodRescue workshop

Adapted from the two supplied workshops and Chapter 4. The user selected **FoodRescue: Eureka + Surprise**. JobBoard's Candidat/Job/Meeting/Notification examples are not imported or claimed as completed. Other students' services are unchanged.

## Implemented

- Eureka server at `Backend/eureka`, port 8761; `@EnableEurekaServer`; no self-registration or registry fetching.
- Eureka client on Surprise with Spring Cloud 2025.1.4 and explicit `@EnableDiscoveryClient`. Java 17 and Boot 4.1.2 are preserved; no compatibility check is disabled.
- Two instances, 8086 and 8087, under **SURPRISE**, each with a distinct ID and correct info/health URLs.
- Actuator health, info and metrics. The workshop profile additionally exposes detailed health and writable loggers and binds the service to localhost.
- `SurpriseSchemaHealthIndicator`, a read-only check for all five tables, using Boot 4's health contributor interfaces.
- Real Actuator health published to Eureka (`eureka.client.healthcheck.enabled=true`).

Five entities, the migrations, PostgreSQL and the exact Hello response are preserved. No business endpoints are added.

## 1. Prepare the database and build

Open PowerShell in the `FoodRescueTN-4DAS_I2` repository root. Start Docker Desktop, then:

```powershell
docker compose -f Backend/microservices/surprise/compose.yaml up -d --wait postgres
mvn -f Backend/eureka/pom.xml clean package
mvn -f Backend/microservices/surprise/pom.xml clean package
```

Alternatively use the dedicated native PostgreSQL instance on 5546. Do not start two databases on that port or stop the unrelated PostgreSQL server on 5432. The database is `surprise_basket_db`; credentials/overrides are described in README.

## 2. Start three terminals

Keep all terminals open, each at the repository root.

Terminal 1:

```powershell
java -jar Backend/eureka/target/eureka-0.0.1-SNAPSHOT.jar --spring.profiles.active=workshop
```

Terminal 2:

```powershell
java -jar Backend/microservices/surprise/target/Surprise-0.0.1-SNAPSHOT.jar --spring.profiles.active=workshop --server.port=8086
```

Terminal 3:

```powershell
java -jar Backend/microservices/surprise/target/Surprise-0.0.1-SNAPSHOT.jar --spring.profiles.active=workshop --server.port=8087
```

Open [Eureka](http://localhost:8761): expect **SURPRISE / UP (2)** after registration. Both instances share one logical service's database. Click each instance to open its `/actuator/info`.

In IntelliJ run EurekaApplication, then two SurpriseApplication configurations with active profile `workshop` and program arguments `--server.port=8086` / `--server.port=8087`.

## 3. Test with a browser, Postman or curl

```powershell
curl.exe -i http://localhost:8086/api/surprise-baskets/hello
curl.exe -i http://localhost:8087/api/surprise-baskets/hello
curl.exe http://localhost:8086/actuator/health
curl.exe http://localhost:8086/actuator/info
curl.exe http://localhost:8086/actuator/metrics
curl.exe http://localhost:8086/actuator/metrics/jvm.memory.used
```

Hello must return 200 and exactly `hello im surprise busket`. Health should be `UP`, including PostgreSQL `db`, `surpriseSchema` and standard components. Info contains the service name, version, description and team name. The registered URLs are `/actuator/info` and `/actuator/health`.

## 4. HTTP metrics worksheet answer

Send Hello several times, then:

```powershell
curl.exe http://localhost:8086/actuator/metrics/http.server.requests
curl.exe "http://localhost:8086/actuator/metrics/http.server.requests?tag=status:200"
curl.exe "http://localhost:8086/actuator/metrics/http.server.requests?tag=status:200&tag=uri:/api/surprise-baskets/hello"
```

`COUNT` is the request count for the selected series, `TOTAL_TIME` its total duration, and `MAX` the maximum duration retained in the current metric time window, in seconds. `tag=status:200` filters successful 200 responses; the URI tag isolates Hello. Counts are per process, reset on restart, and can include observability requests. Metrics appear after activity occurs. Actual snapshot values are recorded in the verification report.

## 5. Change a logger without restarting

In Postman use POST, URL `http://localhost:8086/actuator/loggers/foodrescuetn4das_i2.surprise`, Body -> raw -> JSON:

```json
{"configuredLevel":"DEBUG"}
```

Expect **204 No Content**. GET the same URL and check `effectiveLevel=DEBUG`. Restore inheritance with POST body:

```json
{"configuredLevel":null}
```

Normal mode does not expose loggers or health details. The local-only workshop profile exposes loggers; env, shutdown and wildcard exposure remain disabled.

## 6. Database failure and recovery

Stop only the service's database:

```powershell
docker compose -f Backend/microservices/surprise/compose.yaml stop postgres
```

For native PostgreSQL use `pg_ctl -D <dedicated-data-directory> -m fast -w stop` for the 5546 instance.

GET `/actuator/health` on both ports: expect **503 DOWN**, including `db` and `surpriseSchema`. Wait for health propagation and refresh Eureka: the instances should become **DOWN** while Java processes keep running. Hello still returns 200 because it does not use PostgreSQL.

Restore PostgreSQL:

```powershell
docker compose -f Backend/microservices/surprise/compose.yaml start postgres
```

For native PostgreSQL restart the same data directory on 5546. Health and Eureka should return to **UP**. The live verification restores the database before completion.

Heartbeats default to 30 seconds and leases to 90 seconds. Status propagation is asynchronous; allow approximately a heartbeat plus cache/processing delay. A crash instead waits for lease expiration, eviction and caches. Self-preservation stays enabled, so a low-renewal warning can appear in a small demo and can delay eviction.

## Standalone mode, automated tests and evidence

Without the `workshop` profile, Eureka is disabled by default; Hello remains independently runnable. Optional configuration: `EUREKA_ENABLED=true`, `EUREKA_SERVER_URL=http://127.0.0.1:8761/eureka/`. The workshop profile explicitly enables discovery. It also configures short database connection timeouts for the failure exercise.

Create `surprise_basket_test_db` once if needed, then run:

```powershell
mvn -f Backend/eureka/pom.xml clean verify
mvn -f Backend/microservices/surprise/pom.xml clean verify
```

The separate integration database uses transaction rollback. Eureka's test uses a random port. See [actual results and screenshots](WORKSHOP_VERIFICATION.md). The live recovery check waits for asynchronous discovery-health refresh, which can temporarily retain the previous status after PostgreSQL returns.

Team: **FoodRescue TN**. Surprise contributor: **Kazro5**, the supplied Git author name. Other members' names must be added by the team. No workshop changes have been committed or pushed.

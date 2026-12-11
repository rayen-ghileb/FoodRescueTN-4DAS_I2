# User centralized Swagger fix — 11 December 2026

The Gateway change is implemented, tested and running. Final live User validation and stale-lease cleanup remain blocked because the shared Eureka and remote services became unreachable during this task.

## Confirmed root cause

Eureka listed two **UP** instances under `USER-SERVICE`:

| Instance ID | Advertised address | Direct test |
|---|---|---|
| `localhost:user-service:8081` | `192.168.106.1:8081` | Hello and docs timed out |
| `user-service:192.168.1.207:8081` | `192.168.1.207:8081` | Hello and OpenAPI JSON both HTTP 200 |

The obsolete entry's last heartbeat was **15:04:27 UTC**; the current entry's heartbeat was **15:47:16 UTC** when inspected. The obsolete lease had stopped renewing over 40 minutes earlier but was still advertised UP. This is consistent with stale leases remaining under Eureka self-preservation; self-preservation and lease settings were not changed.

Three consecutive pairs reproduced the reported pattern exactly:

| Call in each pair | Result |
|---|---|
| `GET /users/hello` | 200 |
| `GET /docs/user` | 503 |

Both routes resolve **the same `USER-SERVICE` ID** and share the default Round Robin selection. Alternating calls selected the working address for hello and the stale address for docs. A single successful business call therefore did not prove every registered instance worked.

`application.yml` already mapped User docs correctly to `/v3/api-docs`. Matching uses the same path; Surprise correctly uses `/api/surprise-baskets/v3/api-docs`. All seven use `lb://` discovery. There is no separate custom WebClient to configure: Java documentation routes and YAML business routes use Gateway's reactive LoadBalancer/Netty routing. No IP-specific route was added.

## Changes

- `src/main/java/foodrescuetn4das_i2/gateway/OpenApiGatewayRoutes.java`: one additional attempt for **GET documentation requests only**, on connection/DNS failures. It uses Gateway's built-in Retry filter and default Round Robin for all seven services. Explicit order 2 places it inside the existing connection-error handler (order 1), so failures can be retried before conversion to 503.
- `src/main/java/foodrescuetn4das_i2/gateway/UpstreamConnectionFilter.java`: log the selected host, port and exception type on an exhausted connection failure. No headers, credentials or query strings are logged.
- `src/main/resources/application.yml`: explanatory comment only; service IDs, paths and configuration values are unchanged. Global business retries remain disabled.
- `src/test/java/foodrescuetn4das_i2/gateway/OpenApiFailoverTests.java`: three regression tests covering all seven docs routes with one dead and one live instance, unchanged 401/403/404/500/503 responses, and no retry of business writes.
- This report and `validation/user-*.json`, `validation/swagger-network-check.json`, `validation/user-swagger-tests.txt`: actual test evidence.

The documentation retry is bounded to **two total attempts**. It does not remove bad registrations or guarantee success if multiple selected instances are unreachable. Authentication errors and other backend HTTP responses are preserved, not retried. Business routes receive no new retry behavior. OpenAPI security schemes remain intact and `servers: [{url: "/"}]` still keeps Try it out on the Gateway origin.

The [Spring Cloud Gateway Retry documentation](https://docs.spring.io/spring-cloud-gateway/reference/spring-cloud-gateway-server-webflux/gatewayfilter-factories/retry-factory.html) describes method/exception filtering and execution of downstream filters on retry. Default HTTP-status retries were explicitly cleared here.

## Build and restart

The final test run passed **11 tests, 0 failures, 0 errors**: eight existing Gateway tests and three new failover tests. The new tests repeatedly retrieve documents for all seven logical services despite a dead registration and verify OpenAPI 3.1, correct path mapping, Gateway-relative servers and retained security.

The first version of the added retry failed its regression tests because the connection-error handler ran inside the retry. Explicit ordering fixed that; only the passing version was packaged.

Maven packaging initially failed because Windows locked the running Gateway JAR. Only tracked Gateway PID 37312 was stopped, then packaging succeeded. Tests were skipped only for this packaging step because the unchanged code had just passed all 11 tests. Gateway restarted as PID 46820 with the original team Eureka/IP/port configuration. Matching PIDs 36548, 24288 and 36776 were not restarted. No User service, database, security settings, monitoring containers or colleague processes were changed.

## Actual final HTTP results

The shared registry became unreachable before cleanup/restart validation. Direct requests to Eureka `192.168.1.228:8761`, User `192.168.1.207:8081` and Surprise `192.168.1.135:8086` timed out. The restarted Gateway therefore had no fetched service registry.

| Requested endpoint | Final HTTP result |
|---|---:|
| `/users/hello` | 503 |
| `/docs/user` | 503 |
| `/docs/matching` | 503 |
| `/docs/surprise` | 503 |
| `/swagger-ui.html` | 200 after its normal redirect |

All three direct Matching hello endpoints still returned **200**, with the correct instance headers. All four Prometheus targets were **UP** after Gateway restart. Monitoring configuration and Grafana were not modified. Live Gateway Round Robin and User Swagger Try it out could not be revalidated without shared discovery; they are not claimed as passing live tests. The automated tests verified User's Gateway-relative server URL, but an actual live User browser execution remains pending.

## Remaining work when the team network returns

1. Verify the shared Eureka and current User address are reachable again. Gateway is left running with normal Eureka reconnection enabled.
2. Recheck the obsolete User entry's heartbeat and remove only `localhost:user-service:8081` if it remains stale. The attempted cleanup stopped at the initial registry GET timeout; **no User lease was deleted**.
3. Wait for normal registry/cache refresh, then repeat the five HTTP checks and execute User's GET `/users/hello` from central Swagger. Its request URL should be `http://localhost:8090/users/hello` or the LAN Gateway origin, depending on where Swagger is opened.
4. The User owner should retain its unique current IP/port instance ID so the old registration is not recreated. No change to that microservice was made here.

Do not disable Eureka self-preservation or add write retries to conceal stale registrations. No commit or push was performed.

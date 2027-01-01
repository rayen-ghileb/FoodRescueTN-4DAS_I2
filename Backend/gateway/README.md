# FoodRescue TN shared Gateway

Use this module (`Backend/gateway`), not the preserved older `Backend/api-gateway` folder.

Angular and Swagger call Gateway **8090**. Gateway reads **Eureka 8761**, then uses `lb://SERVICE-NAME` and Spring Cloud's default Round Robin to choose a service instance. Actuator supplies metrics to the existing Prometheus/Grafana containers.

```mermaid
flowchart LR
  Client[Angular / Swagger] --> Gateway[Gateway 8090]
  Gateway -. discovers .-> Eureka[Eureka 8761]
  Gateway --> M1[Matching 8082]
  Gateway --> M2[Matching 8182]
  Gateway --> M3[Matching 8282]
  Gateway --> Team[Six teammate services]
  M1 & M2 & M3 --> DB[(PostgreSQL / PostGIS)]
  Gateway & M1 & M2 & M3 --> Prometheus[Prometheus 9090]
  Prometheus --> Grafana[Grafana 3000]
```

## Start after reopening the project

Run from the repository root in PowerShell. Java 17, PostgreSQL/PostGIS and Docker Desktop must be running. Keep `DB_PASSWORD` in your shell or the ignored `Backend/microservices/matching/.env.local` file (`DB_PASSWORD=your-existing-password`). Optional `DB_URL` and `DB_USER` are inherited from your shell. Never commit credentials.

```powershell
cd D:\Distribution-Web-Proj\FoodRescueTN-4DAS_I2
# Stop only processes previously started by these scripts (safe if none exist).
.\Backend\gateway\scripts\Stop-Demo.ps1
# Build all three projects, reuse/start local Eureka, start replicas then Gateway/monitoring.
.\Backend\gateway\scripts\Start-LocalDemo.ps1
```

Use `-SkipBuild` only when the current sources were already built. Running only `MatchingApplication` in IntelliJ does not start Eureka or Gateway. Stop the script-owned instance before running the same port in IntelliJ; do not run both.

- Swagger: http://localhost:8090/swagger-ui.html
- Hello through Gateway: http://localhost:8090/api/matching/hello
- Eureka: http://localhost:8761
- Grafana: http://localhost:3000/d/foodrescue-overview
- Prometheus targets: http://localhost:9090/targets

## Tests and shutdown

```powershell
.\Backend\gateway\scripts\Check-Discovery.ps1
.\Backend\gateway\scripts\Test-Gateway.ps1
.\Backend\gateway\scripts\Test-RoundRobin.ps1
.\Backend\gateway\scripts\Test-Failover.ps1   # local mode; stops/restores only owned replica 8182
.\Backend\gateway\scripts\Test-Monitoring.ps1
.\Backend\gateway\scripts\Stop-Demo.ps1
```

Logs, PID records and fresh test JSON go under `Backend/gateway/target/demo/` (ignored). `Stop-Demo` verifies PID, start time and JAR. Windows termination is followed by explicit cancellation of that owned Eureka lease; client cache convergence still takes time. Existing externally started Eureka and monitoring containers remain running. To stop monitoring deliberately: `docker compose -f Backend/monitoring/compose.yaml stop`.

## Team Wi-Fi

Use the actual Wi-Fi IPv4 shown by `Get-NetIPAddress -AddressFamily IPv4`. On 11 December this computer used **192.168.1.134**; check again after changing networks.

```powershell
.\Backend\gateway\scripts\Start-TeamDemo.ps1 -ServiceIp 192.168.1.134 -EurekaUrl http://192.168.1.228:8761/eureka/
.\Backend\gateway\scripts\Check-Discovery.ps1 -EurekaUrl http://192.168.1.228:8761/eureka/
```

This replaces only script-owned Matching/Gateway processes, registers three replicas with LAN addresses, and uses the existing shared Eureka. If another UP team Gateway exists on another address, it starts Matching only. `-MatchingOnly` also selects that behavior. Otherwise the team Gateway listens on all local interfaces, explicitly for this trusted LAN. Do not publish these development ports to the Internet. The local Gateway defaults to loopback. Existing monitoring ports stay loopback-only; no firewall rules are changed.

For one service only, use `Start-Service.ps1 -Service Eureka`, `-Service Gateway`, or `-Service Matching -Port 8082`. Add `-Mode Team -ServiceIp <your-LAN-IP> -EurekaUrl <registry-URL>` for team clients. Use `-ValidateSchema` for additional Matching replicas. `Start-Monitoring.ps1` reuses the existing containers.

## Routes and central docs

| Service | Business paths | Docs |
|---|---|---|
| Matching | `/api/matching/**`, `/api/matches/**`, `/api/pickups/**`, `/api/assignments/**` | `/docs/matching` |
| Donation | `/api/offers/**`, `/api/reservations/**` | `/docs/donation` |
| Partner | `/api/partners/**`, `/api/partner/hello` -> `/hello` | `/docs/partner` |
| Impact | `/api/impact/**` | `/docs/impact` |
| Volunteer | `/volunteer/**` | `/docs/volunteer` |
| Surprise | `/api/surprise-baskets/**` | `/docs/surprise` |
| User | `/api/users/**`, `/users/hello` | `/docs/user` |

Swagger provides seven separate definitions. Its server URL `/` keeps Try it out on the Gateway. Missing services return an error for their own document; available definitions remain usable. The Gateway preserves backend security declarations and authorization headers. Keycloak enforcement remains unfinished team work.

Each route ID is configurable using `MATCHING_SERVICE_ID`, `DONATION_SERVICE_ID`, etc. Docs paths use `MATCHING_DOCS_PATH`, etc. Surprise defaults to `/api/surprise-baskets/v3/api-docs`; others to `/v3/api-docs`. `FRONTEND_ORIGIN` defaults to `http://localhost:4200`. Internal Matching simulation and discovery-generated routes are excluded. Gateway exposes only health, info, metrics and prometheus Actuator endpoints.

The diagnostic `X-Matching-Instance` header exists only with Matching's `demo` profile, and only on hello. No custom balancing algorithm or automatic write retry was added. The first replica initializes the existing schema; others validate it. Read-only load testing does not establish that every business write is safe concurrently.

Docker builds use the existing Dockerfile. In a container, explicitly set `GATEWAY_BIND_ADDRESS=0.0.0.0`, a reachable `EUREKA_SERVER_URL` and `SERVICE_IP`, and publish only the intended host interface. Container/LAN addresses must be reachable by registry clients.

See [branch audit](BRANCH_AUDIT.md) for exact endpoints and source/runtime mismatches, and [implementation and test report](../../GATEWAY_REPORT.md) for measured results and selective Git commands.

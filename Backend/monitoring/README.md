# FoodRescue TN monitoring

Shared development-only monitoring: Spring Boot Actuator -> Prometheus -> Grafana. Matching & Pickup is enabled by the main patch; no other business services are changed by that patch.

## Start on Windows

1. Reload the Matching Maven project, start PostgreSQL and MatchingApplication normally (port 8082). Keep your existing Eureka and database environment variables.
2. Verify `http://localhost:8082/actuator/prometheus` returns metrics. It must return HTTP 200, not 404 or 401.
3. Start Docker Desktop. In CMD, from the repository root:

```bat
cd Backend\monitoring
copy .env.example .env
notepad .env
```

Set `GRAFANA_ADMIN_PASSWORD` to a strong local password. Save and close Notepad. Do not commit `.env`.

```bat
docker compose config --quiet
docker compose run --rm --no-deps --entrypoint /bin/promtool prometheus check config /etc/prometheus/prometheus.yml
docker compose up -d
docker compose ps
```

- Prometheus targets: http://localhost:9090/targets — Matching should be UP after a scrape.
- Grafana: http://localhost:3000 — username `admin`, password from `.env` (first initialization only).
- Dashboard: http://localhost:3000/d/foodrescue-overview — provisioned automatically.

Send several requests to http://localhost:8082/api/matching/hello or test Swagger. Allow at least two scrapes for rate-based panels. Database panels may show no data for services without HikariCP. Availability measures successful scrapes, not complete business health.

## Monitor other PCs (optional)

Apply the optional team metrics patch to the exact supplied versions, or have each service owner add the Actuator and Prometheus dependencies and expose `prometheus` alongside existing endpoints. Set `management.metrics.distribution.percentiles-histogram.http.server.requests=true` for p95 charts. Preserve existing ports, management paths, security, and database settings. The other modules in the provided archive are not configured with unique ports; confirm actual running ports rather than assuming the proposed team allocation.

Edit `prometheus/targets/team.yml` and replace `[]` with entries using actual reachable host IPs and ports. Example (illustrative):

```yaml
- targets: ['172.20.10.5:8086']
  labels:
    service: surprise-basket-service
```

If a service uses a different metrics path, add `metrics_path: /actual/path` under its labels. To monitor Matching from a different PC, replace `host.docker.internal:8082` in `matching.yml` with the real Matching PC address and port. The file-based target configuration reloads automatically. Verify all endpoints from the monitoring host, and allow TCP access only from the monitoring host on a trusted private network. Do not expose the unauthenticated Actuator endpoints publicly. Eureka registration is independent of monitoring; targets are configured explicitly.

If a port is occupied, change `GRAFANA_PORT` or `PROMETHEUS_PORT` in `.env`. Do not start a second stack if your team already has shared Grafana/Prometheus: reuse that stack and configure its scrape targets/dashboard instead. If Docker cannot reach Matching, confirm it is bound to a reachable interface and inspect Windows Firewall. Check `docker compose logs prometheus grafana` and Prometheus `/targets` for details.

Stop without removing data: `docker compose down`. The named volumes preserve monitoring data and Grafana credentials; changing `.env` does not reset an existing Grafana admin account.

This configuration is for a private development environment, not a production deployment. Grafana and Prometheus host ports bind to loopback only. No alerting or external access is configured.

## Shared Gateway and replica demo

The existing dashboard now includes Gateway 8090 and Matching 8082, 8182 and 8282. It keeps its original UID and panels, adds per-instance totals and latency, HTTP status classes, and a percentage panel for successful Matching hello requests. Counts since service start include direct calls and readiness checks as well as Gateway traffic; they are not the isolated 30-request test counts. Rates need at least two scrapes, and quiet windows may show NaN instead of a meaningful percentage.

From the repository root:

```powershell
.\Backend\gateway\scripts\Start-Monitoring.ps1
.\Backend\gateway\scripts\Test-Monitoring.ps1
```

All four targets were verified UP on 11 December 2026. The Docker Prometheus container reached the local loopback Gateway through `host.docker.internal` on this Docker Desktop installation; verify again on another machine. Grafana loaded all 12 provisioned panels and its datasource health returned OK. Gateway has no database pool, so three HikariCP series are expected for the three Matching replicas. Team metrics require each teammate to configure their own reachable target and security.

The demo does not create new monitoring containers or volumes. See [Gateway README](../gateway/README.md) and [test report](../../GATEWAY_REPORT.md).

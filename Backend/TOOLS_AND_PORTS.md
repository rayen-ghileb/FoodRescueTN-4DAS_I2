# FoodRescue TN – Tools, ports and access

Everything below runs on `localhost` during development. From another PC on the same network, replace `localhost` with the IP of the PC that runs the tool (`ipconfig` → Wi-Fi IPv4).

## Overview

| Tool | Port | Open in the browser | Login | Started from |
| --- | --- | --- | --- | --- |
| **Surprise service** (API) | `8086` | http://localhost:8086/api/surprise-baskets/hello | – | IntelliJ `SurpriseApplication` or `microservices/surprise/compose.yaml` |
| **Surprise Swagger UI** | `8086` | http://localhost:8086/api/surprise-baskets/swagger-ui.html | – | comes with the Surprise service |
| **Surprise OpenAPI JSON** | `8086` | http://localhost:8086/api/surprise-baskets/v3/api-docs | – | comes with the Surprise service |
| **Surprise health** | `8086` | http://localhost:8086/actuator/health | – | comes with the Surprise service |
| **Surprise metrics** (for Prometheus) | `8086` | http://localhost:8086/actuator/prometheus | – | comes with the Surprise service |
| **PostgreSQL** `surprise_basket_db` | `5546` | – (use psql / IntelliJ Database tool) | `surprise_basket` / `surprise_local_dev` | `pg_ctl` or `microservices/surprise/compose.yaml` |
| **Eureka dashboard** | `8761` | http://localhost:8761 | – | `eureka` (IntelliJ `EurekaApplication`) |
| **API Gateway** | `8080` (`8090` if 8080 is busy) | http://localhost:8080/api/surprise-baskets/hello | – | `gateway` (IntelliJ `GatewayApplication`) |
| **Swagger through the Gateway** | `8080` | http://localhost:8080/api/surprise-baskets/swagger-ui.html | – | Gateway + Surprise |
| **Gateway routes** | `8080` | http://localhost:8080/actuator/gateway/routes | – | Gateway |
| **Prometheus** | `9090` | http://localhost:9090 | – | `monitoring/docker-compose.yml` |
| **Prometheus targets** | `9090` | http://localhost:9090/targets | – | `monitoring/docker-compose.yml` |
| **Grafana** | `3000` | http://localhost:3000 | `admin` / `admin` (local default) | `monitoring/docker-compose.yml` |

All credentials above are local development defaults. Change them with environment variables (`DB_PASSWORD`, `GRAFANA_ADMIN_PASSWORD`) on any shared machine.

On this team's laptops port `8080` may already be used (for example by an Oracle database listener). Start the Gateway with `GATEWAY_PORT=8090` and use `8090` in the URLs above.

## Start order

1. **PostgreSQL**
   ```powershell
   cd Backend\microservices\surprise
   docker compose up -d --wait postgres
   ```
   or, with the native instance: `pg_ctl -D <data-dir> -o "-p 5546 -h 127.0.0.1" -w start`
2. **Eureka** – `Backend\eureka` → `.\mvnw.cmd spring-boot:run` → http://localhost:8761
3. **Surprise** – IntelliJ ▶ with `EUREKA_ENABLED=true` (and `EUREKA_SERVER_URL` for a team Eureka)
4. **Gateway** – `Backend\gateway` → `.\mvnw.cmd spring-boot:run`
5. **Prometheus + Grafana**
   ```powershell
   cd Backend\monitoring
   docker compose up -d --wait
   ```

Stop monitoring with `docker compose down` (data is kept in volumes; `docker compose down -v` deletes it).

## Docker images

| Image | Build | Run |
| --- | --- | --- |
| `foodrescue/surprise-service:0.0.1` | `docker build -t foodrescue/surprise-service:0.0.1 Backend/microservices/surprise` | `cd Backend/microservices/surprise; docker compose up -d --build` (service + its PostgreSQL) |
| `foodrescue/gateway:0.0.1` | `docker build -t foodrescue/gateway:0.0.1 Backend/gateway` | `docker run -p 8080:8080 -e EUREKA_SERVER_URL=http://host.docker.internal:8761/eureka/ foodrescue/gateway:0.0.1` |
| `prom/prometheus:v3.5.0` | pulled | `Backend/monitoring/docker-compose.yml` |
| `grafana/grafana:12.1.0` | pulled | `Backend/monitoring/docker-compose.yml` |

Both service images are multi-stage: Maven builds the jar, then only a Java 17 JRE and the jar are kept, running as a non-root user.

## Monitoring: how it works

```text
Surprise :8086 ─┐
                ├──/actuator/prometheus──►  Prometheus :9090  ──►  Grafana :3000
Gateway  :8080 ─┘      (every 15 s)        (stores metrics)       (dashboards)
```

- Each Spring Boot service exposes its metrics in Prometheus format at `/actuator/prometheus` (Micrometer + `micrometer-registry-prometheus`). Every metric is tagged with `application=<service name>`.
- Prometheus (`monitoring/prometheus/prometheus.yml`) scrapes the services every 15 seconds. It runs in Docker and reaches the services on the host through `host.docker.internal`.
- Grafana is provisioned automatically: the **Prometheus** data source and the **FoodRescue TN – Services** dashboard are created at start-up (`monitoring/grafana/`).

### Check that it works

1. Open http://localhost:9090/targets – `surprise-service` and `gateway` should be **UP**.
   A target that is not running shows **DOWN**; that is normal (e.g. `:8087` when no second Surprise instance runs).
2. In Prometheus, run a query such as:
   ```promql
   sum by (uri, status) (rate(http_server_requests_seconds_count{application="Surprise"}[1m]))
   ```
3. Open http://localhost:3000, log in, then **Dashboards → FoodRescue TN → FoodRescue TN – Services**.
   Call a few endpoints in Swagger and watch the panels update (refresh every 10 s).

### Dashboard panels

| Panel | Meaning |
| --- | --- |
| Service status | `up` metric: 1 = Prometheus can scrape the service |
| Requests per second | traffic per endpoint |
| Latency p95 | 95 % of requests are faster than this |
| Error responses | 4xx / 5xx per second (e.g. 404, 409 business rules) |
| JVM heap used | memory used by each service |
| Database connections | active / idle Hikari connections to PostgreSQL |
| Process CPU usage | CPU used by each service |

### Add another microservice to monitoring

1. In its `pom.xml`: `spring-boot-starter-actuator` + `micrometer-registry-prometheus`.
2. In its properties: `management.endpoints.web.exposure.include=health,info,prometheus` and `management.metrics.tags.application=${spring.application.name}`.
3. Add a job in `monitoring/prometheus/prometheus.yml`:
   ```yaml
   - job_name: donation-service
     metrics_path: /actuator/prometheus
     static_configs:
       - targets: ["host.docker.internal:8081"]
   ```
4. `docker compose restart prometheus` in `Backend/monitoring`.

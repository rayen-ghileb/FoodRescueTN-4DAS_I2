# FoodRescue TN API Gateway

Spring Cloud Gateway (WebFlux) registered in Eureka. Every client call enters here and is load-balanced to the services by their Eureka name (`lb://`).

| | |
| --- | --- |
| Port | `8090` (`GATEWAY_PORT`) |
| Eureka | `EUREKA_SERVER_URL`, default `http://127.0.0.1:8761/eureka/` |
| Routes | `GET /actuator/gateway/routes` |

## Routes

| Id | Path | Target |
| --- | --- | --- |
| `surprise-service` | `/api/surprise-baskets/**` | `lb://SURPRISE` |

Add one route per microservice in `src/main/resources/application.yml`:

```yaml
- id: donation-service
  uri: lb://DONATION-OFFER-SERVICE
  predicates:
    - Path=/api/offers/**,/api/reservations/**
```

## API documentation through the Gateway

The Surprise service serves its Swagger UI and OpenAPI JSON under its own prefix, so the same route exposes them:

- Swagger UI: `http://<gateway>:8090/api/surprise-baskets/swagger-ui.html`
- OpenAPI JSON: `http://<gateway>:8090/api/surprise-baskets/v3/api-docs`

`trusted-proxies` makes the Gateway add `X-Forwarded-*` headers for requests from local/private networks. The services use them (`server.forward-headers-strategy=framework`), so Swagger "Try it out" and `Location` headers point to the Gateway, not to the service port.

## Run

Start Eureka first, then:

```powershell
.\mvnw.cmd spring-boot:run
```

If port 8090 is busy, choose another one: `$env:GATEWAY_PORT="8091"; .\mvnw.cmd spring-boot:run`

On a shared network, register with the team Eureka:

```powershell
$env:EUREKA_SERVER_URL="http://<eureka-pc-ip>:8761/eureka/"
$env:SERVICE_IP="<this-pc-ip>"
.\mvnw.cmd spring-boot:run
```

## Docker and monitoring

```powershell
docker build -t foodrescue/gateway:0.0.1 .
docker run -p 8090:8090 -e EUREKA_SERVER_URL=http://host.docker.internal:8761/eureka/ foodrescue/gateway:0.0.1
```

Metrics for Prometheus: `/actuator/prometheus`. All ports and tools: [TOOLS_AND_PORTS.md](../TOOLS_AND_PORTS.md).

Keycloak JWT validation (401 without a token, 403 with the wrong role) is still to be added here.

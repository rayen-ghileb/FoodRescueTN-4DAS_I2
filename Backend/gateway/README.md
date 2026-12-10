# FoodRescue TN API Gateway

Spring Cloud Gateway (WebFlux) registered in Eureka. Every client call enters here and is load-balanced to the services by their Eureka name (`lb://`).

| | |
| --- | --- |
| Port | `8080` (`GATEWAY_PORT`) |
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

- Swagger UI: `http://<gateway>:8080/api/surprise-baskets/swagger-ui.html`
- OpenAPI JSON: `http://<gateway>:8080/api/surprise-baskets/v3/api-docs`

`trusted-proxies` makes the Gateway add `X-Forwarded-*` headers for requests from local/private networks. The services use them (`server.forward-headers-strategy=framework`), so Swagger "Try it out" and `Location` headers point to the Gateway, not to the service port.

## Run

Start Eureka first, then:

```powershell
.\mvnw.cmd spring-boot:run
```

If port 8080 is busy: `$env:GATEWAY_PORT="8090"; .\mvnw.cmd spring-boot:run`

On a shared network, register with the team Eureka:

```powershell
$env:EUREKA_SERVER_URL="http://<eureka-pc-ip>:8761/eureka/"
$env:SERVICE_IP="<this-pc-ip>"
.\mvnw.cmd spring-boot:run
```

Keycloak JWT validation (401 without a token, 403 with the wrong role) is still to be added here.

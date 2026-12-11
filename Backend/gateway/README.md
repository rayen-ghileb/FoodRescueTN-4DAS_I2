# FoodRescue TN API Gateway

Spring Cloud Gateway (WebFlux) registered in Eureka. Every client call enters here and is load-balanced to the services by their Eureka name (`lb://`).

| | |
| --- | --- |
| Port | `8090` (`GATEWAY_PORT`) |
| Eureka | `EUREKA_SERVER_URL`, default `http://127.0.0.1:8761/eureka/` |
| Routes | `GET /actuator/gateway/routes` |

## Routes

API paths come from `Documentation/FoodRescue_TN_API_Contracts_V2.pdf`. Every target is `lb://<EUREKA-NAME>`: the Gateway asks Eureka for the instances and load-balances between them (round robin), so no IP or port is hard-coded.

| Service (Eureka name) | API route | Docs route |
| --- | --- | --- |
| Donation (`DONATION-OFFER-SERVICE`) | `/api/offers/**`, `/api/reservations/**` | `/docs/donation/**` |
| Matching (`MATCHING-PICKUP-SERVICE`) | `/api/matches/**`, `/api/pickups/**`, `/api/assignments/**`, `/api/local/**` | `/docs/matching/**` |
| Partner (`PARTNER-SERVICE`) | `/api/partners/**` | `/docs/partner/**` |
| Impact (`IMPACT`) | `/api/impact/**` | `/docs/impact/**` |
| Volunteer (`VOLUNTEER`) | `/api/drivers/**` | `/docs/volunteer/**` |
| User (`USER-SERVICE`) | `/api/users/**`, `/api/notifications/**` | `/docs/user/**` |
| Surprise (`SURPRISE`) | `/api/surprise-baskets/**` (API and docs) | same route |

A service that is not registered in Eureka answers **503**.

## API documentation through the Gateway (all services)

One Swagger UI for the whole team: **`http://<gateway>:8090/swagger-ui.html`**. Choose the service in "Select a definition" (top right).

- Surprise: `/api/surprise-baskets/v3/api-docs`
- Other services: `/docs/<service>/v3/api-docs`. `StripPrefix=2` forwards it to the service's default `/v3/api-docs`, and "Try it out" calls `/docs/<service>/api/...`, which also goes through the Gateway.

What each service needs so that it appears in this Swagger UI:

1. `spring-cloud-starter-netflix-eureka-client` and `springdoc-openapi-starter-webmvc-ui` in its `pom.xml`;
2. in `application.properties`:

```properties
spring.application.name=partner-service    # the Eureka name used by the route
eureka.client.service-url.defaultZone=${EUREKA_SERVER_URL:http://127.0.0.1:8761/eureka/}
eureka.instance.prefer-ip-address=true
eureka.instance.ip-address=${SERVICE_IP:127.0.0.1}
server.forward-headers-strategy=framework  # so "Try it out" uses the Gateway URL
```

## Load balancing demo

Start two instances of the same service on different ports (for example Surprise with `SERVER_PORT=8086` and `SERVER_PORT=8087`). Both appear under one name in Eureka, and calls through the Gateway alternate between them. If one instance stops, the Gateway keeps sending calls to the other.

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

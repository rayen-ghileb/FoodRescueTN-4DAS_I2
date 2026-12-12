# Team branch audit — 11 December 2026

Fetched and read each service's own remote branch without switching or merging. Working branch remains `feature/matching-pickup`. These are source findings, not proof of running remote services.

| Branch | Commit inspected | Application / source port | Discovery and monitoring | OpenAPI |
|---|---|---|---|---|
| donation | be94f32 | conflicting `donation-offer-service` then `eureka-server`; 8761 | client AND server starters; registration/fetch false; Actuator health/info/metrics; no Prometheus | `/v3/api-docs` |
| feature/matching-pickup | 90c3997 | matching-pickup-service / 8082 | Eureka client, Actuator, Prometheus; working tree now supports replicas and local default | `/v3/api-docs` |
| partner | 839bb8f | partner-service / 8083 | Eureka localhost; Actuator health/info; no Prometheus | `/v3/api-docs` |
| impact | bb937ac | Impact / default 8080 | no Eureka/Actuator/Prometheus starters in inspected source | `/v3/api-docs` |
| volunteer | ea8da58 | Volunteer / default 8080 | no Eureka/Actuator/Prometheus starters in inspected source | `/v3/api-docs` |
| Surprise | 58596a2 | Surprise / `${SERVER_PORT:8086}` | Eureka opt-in (`EUREKA_ENABLED`, default false); Actuator/Prometheus present | `/api/surprise-baskets/v3/api-docs` |
| user | 5dae8c2 | user-service / 8081 | Eureka points to team .228; no Actuator/Prometheus dependency found | `/v3/api-docs` |
| main | 4d0a0b6 | inspected project layout and sources | mixed older versions; not used as the latest service contract | service branches take precedence |

No servlet context path was configured in the inspected service properties. All docs paths can be overridden through `<SERVICE>_DOCS_PATH`; service IDs through `<SERVICE>_SERVICE_ID` on the Gateway.

Donation must resolve its duplicate name, port conflict and server/client roles. Impact 8084, Volunteer 8085 and User 8087 are proposed conventions, not actual enforced ports. User currently conflicts with the proposed Donation 8081. Partner uses Boot 3.3.5 / Cloud 2023.0.3 / Springdoc 2.6.0; most other branches use Boot 4.1.2 and Springdoc 3.2.0. No colleague's module was changed.

## Complete confirmed business endpoint inventory

Paths below include controller prefixes. `{id}` denotes an existing resource ID. A path with several methods lists every confirmed method.

| Service | Method and full path |
|---|---|
| Donation | GET, POST `/api/offers`; GET, PUT `/api/offers/{id}`; PATCH `/api/offers/{id}/cancel`; POST `/api/offers/{id}/photos`; POST `/api/offers/{offerId}/reservations`; GET `/api/reservations/{id}`; POST `/api/reservations/{id}/release` |
| Matching | GET `/api/matching/hello`; POST `/api/matches`; GET `/api/matches/{id}`; PATCH `/api/matches/{id}/cancel`; GET, POST `/api/pickups`; GET `/api/pickups/{id}`; POST `/api/pickups/{id}/assign`; PATCH `/api/pickups/{id}/status`; GET `/api/pickups/{id}/history`; PATCH `/api/assignments/{id}/cancel` |
| Partner | GET, POST `/api/partners`; GET, PUT, DELETE `/api/partners/{id}`; PATCH `/api/partners/{id}/status`; PATCH `/api/partners/{id}/trust-score`; GET `/api/partners/{id}/eligibility`; GET `/hello` exposed only as Gateway `/api/partner/hello` |
| Impact | GET `/impact/hello` (only implemented controller endpoint found) |
| Volunteer | GET `/volunteer/hello` (only implemented controller endpoint found) |
| Surprise | GET `/api/surprise-baskets/hello`; GET, POST `/api/surprise-baskets`; GET, PUT, DELETE `/api/surprise-baskets/{id}`; POST `/api/surprise-baskets/{id}/cancel`; GET, POST `/api/surprise-baskets/{id}/descriptions`; DELETE `/api/surprise-baskets/{id}/descriptions/{descriptionId}`; GET, POST `/api/surprise-baskets/orders`; GET `/api/surprise-baskets/orders/{id}`; POST `/api/surprise-baskets/orders/{id}/pay`, `/collect`, `/cancel` |
| User | GET `/users/hello`; GET, POST `/api/users`; GET, PUT, DELETE `/api/users/{id}` |

Matching's local-profile GET/POST `/api/local/candidates` and POST `/api/local/matches/nearest` remain internal. The Gateway does not route `/api/local/**` and removes these paths from its Matching document. Generic `/hello` is not routed. No broad discovery-generated routes are enabled.

## Authentication findings

Surprise declares an OpenAPI bearer scheme/security requirements; its hello operation is public. No runtime token-validation filter was found in the inspected Surprise source. No completed authorization filter was found in the other inspected service sources. Keycloak is still team work. The Gateway forwards Authorization and actor headers and preserves downstream 401/403 and OpenAPI security definitions; it does not disable authentication or claim to implement JWT validation. A declared Swagger scheme alone is not authentication.

## Registry observed after joining the team Wi-Fi

Shared registry: `http://192.168.1.228:8761/eureka/`; this computer Wi-Fi: `192.168.1.134`. Before our team connection, it showed:

| Service | Advertised IP:port | Registry status |
|---|---|---|
| Donation | 192.168.1.228:8761 | UP |
| Impact | 192.168.106.1:8082 | UP |
| Volunteer | 192.168.146.1:8456 | UP |
| Partner | 192.168.64.1:8083 | UP |
| Surprise | 192.168.1.135:8086 | UP |
| User | 192.168.106.1:8081 | UP |

These running settings differ from the fetched branches. The 192.168.106/146/64 addresses are outside this Wi-Fi /24 and must be checked by their owners; an UP lease does not prove the Gateway can reach the advertised address. Donation's advertised 8761 also needs verification. See runtime results in the main report for actual reachability, rather than treating this table as successful integration.

The optional `FoodRescueTN_Shared_Gateway_RoundRobin.patch` was not found in the repository, Desktop, Downloads or supplied attachments. Nothing was applied blindly.

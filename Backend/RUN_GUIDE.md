# FoodRescue TN – Run guide (Eureka + API Gateway)

Each microservice is its **own Spring Boot application with its own port**, in `Backend/microservices/<service>`:

```
Backend/
├── eureka-server            Eureka (8761)
├── gateway                  API Gateway (8090)
└── microservices/
    ├── donation  matching  partner  volunteer  surprise  user  impact
```

Every service registers in **Eureka** under a logical name. The **API Gateway** is the single entry point:
it asks Eureka where each service is (`lb://NAME`) and load-balances between instances (Round Robin by default).

## 1. Ports, names, databases

| Service | Folder (`microservices/`) | Port | Name in Eureka | Database |
| --- | --- | --- | --- | --- |
| Eureka server | `eureka-server` | 8761 | – | – |
| API Gateway | `gateway` | 8090 | `GATEWAY` | – |
| Matching & Pickup | `matching` | 8082 | `MATCHING-PICKUP-SERVICE` | PostgreSQL `matching_db` |
| Donation Offer | `donation` | 8081 | `DONATION-OFFER-SERVICE` | MongoDB `foodrescue_donation` |
| Partner Registry | `partner` | 8083 | `PARTNER-SERVICE` | H2 in memory (demo data) |
| Volunteer Driver | `volunteer` | 8085 | `VOLUNTEER` | PostgreSQL `foodrescue_volunteer` |
| Surprise Basket | `surprise` | 8086 | `SURPRISE` | PostgreSQL `surprise_basket_db` |
| User & Auth | `user` | 8087 | `USER-SERVICE` | H2 file `data/userdb` |

Load-balancer demo instances: Volunteer **8185**, Partner **8183**.
Impact has a Gateway route (`/impact/**`) but no implementation, so the Gateway answers **503** for it. That is expected.

### Local overrides
The run configurations and `start-all.ps1` pass these arguments so that each service joins the **local** Eureka:

| Service | Arguments |
| --- | --- |
| Volunteer | `--server.port=8085` (its file says 8456), local Eureka URL and IP (its file uses a teammate's LAN IP), DB login `foodrescue_volunteer` / `volunteer_local_dev` |
| Surprise | `--eureka.client.enabled=true` (off by default), PostgreSQL on 5432 instead of 5546 |
| User | `--server.port=8087` (8081 is Donation), `--spring.profiles.active=default` (H2 instead of PostgreSQL), local Eureka URL |
| Partner | built with `-Dstart-class=com.foodrescue.partner.PartnerServiceApplication` (its folder has two main classes) |

**Donation** (branch `new-donation`): it used `@EnableEurekaServer`, the
`spring-cloud-starter-netflix-eureka-server` dependency, port 8761 and a second `spring.application.name=eureka-server`,
with registration disabled. Now it is a plain Eureka client on port 8081 named `donation-offer-service`.

## 2. First-time setup

1. **PostgreSQL databases.** Run `.\setup-databases.ps1` and enter the `postgres` password. It creates `matching_db`,
   `surprise_basket_db` and `foodrescue_volunteer` with their logins. Flyway creates the tables on the first start.
2. **MongoDB** must be running as a Windows service on `localhost:27017` for Donation.
3. **Matching** reads the `postgres` password from the `DB_PASSWORD` environment variable (IntelliJ run configuration,
   or `start-all.ps1` asks for it).

## 3. Start everything

**IntelliJ:** open this `Backend` folder. Run **1. Eureka Server** first, then the services (2 to 6b), then **7. API Gateway**.
You can also run the compound **All Services** configuration.

**PowerShell:**
```powershell
.\start-all.ps1 -Build            # first time: builds every service, then starts them
.\start-all.ps1                   # next times
.\start-all.ps1 -SecondInstance   # + 2nd Volunteer and Partner instances (load balancing)
.\stop-all.ps1
```
Wait about 30–60 s: Eureka registrations and the Gateway's registry cache refresh every 30 s.

## 4. Where to go

- **Eureka dashboard:** http://localhost:8761. Every service should be listed as UP.
- **Unified Swagger:** http://localhost:8090/swagger-ui.html. Use the **"Select a definition"** menu.
  Each definition is fetched through the Gateway (`/docs/<service>`), and "Try it out" goes through the Gateway.
- **Through the Gateway (clients use only port 8090):**

| Request | Routed to |
| --- | --- |
| `/api/offers/**`, `/api/reservations/**` | `lb://DONATION-OFFER-SERVICE` |
| `/api/matching/**`, `/api/matches/**`, `/api/pickups/**`, `/api/assignments/**` | `lb://MATCHING-PICKUP-SERVICE` |
| `/api/partners/**`, `/api/partner/hello` | `lb://PARTNER-SERVICE` |
| `/api/drivers/**`, `/api/admin/drivers/**` | `lb://VOLUNTEER` |
| `/api/surprise-baskets/**` | `lb://SURPRISE` |
| `/api/users/**`, `/users/hello` | `lb://USER-SERVICE` |

Quick checks: http://localhost:8090/api/partners (demo partners), http://localhost:8090/api/surprise-baskets,
http://localhost:8090/api/users, http://localhost:8090/api/partner/hello.

## 5. Load-balancing demo

1. Start **LB demo - Partner 2nd instance :8183** (or `.\start-all.ps1 -SecondInstance`). Eureka now shows 2 instances of `PARTNER-SERVICE`.
2. Add these program arguments to **7. API Gateway** and restart it (Chapter 5 workshop, part 3):
   `--logging.level.org.springframework.cloud.gateway=DEBUG --logging.level.reactor.netty.http.client=DEBUG`
3. Call http://localhost:8090/api/partners several times. The Gateway console shows the target instance alternating between
   `:8083` and `:8183`. This is **Round Robin**, the Spring Cloud LoadBalancer default.
4. Stop one instance: once Eureka evicts it (up to ~90 s plus a 30 s cache refresh), all traffic goes to the remaining one.

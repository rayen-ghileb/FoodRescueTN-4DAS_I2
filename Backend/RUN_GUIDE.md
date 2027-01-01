# FoodRescue TN – Run and test guide

## 1. Start

You only need **Docker Desktop** (about 5 GB of free memory).

```powershell
cd Backend
docker compose up -d --build --wait
```

The first time takes 10 to 20 minutes (images and libraries are downloaded); after that, about 2 minutes.

| Address | What | Account |
| --- | --- | --- |
| http://localhost:4200 | **Application** (front end) | see below |
| http://localhost:8090/swagger-ui.html | **Gateway**: Swagger of all the services | see below |
| http://localhost:8761 | Eureka: the 8 registered applications | – |
| http://localhost:8180 | Keycloak administration | `admin` / `admin` |
| http://localhost:15672 | RabbitMQ: exchanges and queues | `foodrescue` / `foodrescue` |

| Test account | Password | Role |
| --- | --- | --- |
| `admin` | `demo` | ADMIN |
| `donor` | `demo` | DONOR |
| `association` | `demo` | ASSOCIATION |
| `driver` | `demo` | DRIVER |
| `citizen` | `demo` | CITIZEN |

```powershell
docker compose ps                         # state of each container
docker compose logs -f surprise-service   # logs of one service
docker compose down                       # stop, the data is kept (add -v to delete it)
```

A port is already used? Copy `.env.example` to `.env` and change it there.

## 2. Test everything (Postman)

Import `Documentation/Postman/FoodRescue_TN.postman_collection.json` and run the folders **in order**. The first one logs in the five accounts; the other requests then use the right token. Each request checks its own answer.

Or without Postman, from the root of the repository:

```powershell
docker run --rm --network host -v "${PWD}/Documentation/Postman:/c" postman/newman:6-alpine run /c/FoodRescue_TN.postman_collection.json
```

## 3. Test one service (Swagger)

Get a token, for example for the citizen (it is copied to the clipboard):

```powershell
(Invoke-RestMethod http://localhost:8180/realms/foodrescue/protocol/openid-connect/token -Method Post -Body @{client_id='foodrescue-web'; grant_type='password'; username='citizen'; password='demo'}).access_token | Set-Clipboard
```

In http://localhost:8090/swagger-ui.html choose the service in **Select a definition**, click **Authorize**, paste the token, then **Try it out**.

### Donation Offer (`/api/offers`)
| Do | Account | Result |
| --- | --- | --- |
| `POST /api/offers` with `donorPartnerId: "1"` | donor | 201: Donation asked Partner Registry, partner 1 is verified |
| Same with `donorPartnerId: "3"` (new installation) | donor | 409: partner 3 is not verified |
| Same | citizen | 403 |
| `POST /api/offers/{id}/reservations` | citizen | 403: only the other services reserve stock |

### Matching & Pickup (`/api/matches`, `/api/pickups`)
| Do | Account | Result |
| --- | --- | --- |
| `POST /api/matches` for 10 kg of an offer | association | 201, and `GET /api/offers/{id}` shows 10 kg less |
| Ask for more than the stock | association | 409 |
| `POST /api/pickups`, then `GET /api/pickups/{id}/drivers` | association | the drivers near the pickup, from Volunteer |
| `POST /api/pickups/{id}/assign` | association | 201, the driver's slot is booked |
| `PATCH /api/pickups/{id}/status` → `IN_TRANSIT`, `DELIVERED` | driver | 200; Impact goes up a few seconds later |

### Partner Registry & Trust (`/api/partners`)
| Do | Account | Result |
| --- | --- | --- |
| `GET /api/partners` | anyone | 200, three demo partners |
| `PATCH /api/partners/3/status` → `VERIFIED` | admin | 200, the association can now receive food |
| Same | association | 403 |
| `GET /api/partners/3/eligibility` | anyone | used by Donation and Matching |

### Volunteer Driver (`/api/drivers`)
| Do | Account | Result |
| --- | --- | --- |
| `POST /api/drivers`, `/me/vehicles`, `/me/location`, `PUT /{id}/availability` | driver | the driver is ready |
| `PATCH /api/admin/drivers/{id}/verification` → `VERIFIED` | admin | needed before a pickup |
| `GET /api/admin/drivers` | donor | 403 |

### Surprise Basket (`/api/surprise-baskets`)
| Do | Account | Result |
| --- | --- | --- |
| `POST /api/surprise-baskets` with the `offerId` and `foodItemId` of an offer | donor | 201; 409 if the offer does not have enough kg |
| `POST /orders` | citizen | 201 with a pickup code; the kg are reserved in Donation |
| `POST /orders/{id}/pay` | citizen | 200 |
| `GET /orders/{id}` | donor | 200, but `pickupCode` is null: the citizen must give it |
| `POST /orders/{id}/collect` with the code | donor | 200; Impact goes up a few seconds later |
| `POST /orders/{id}/cancel` | citizen | 200, the stock goes back to the offer |

### User & Notification (`/api/users`, `/api/notifications`)
| Do | Account | Result |
| --- | --- | --- |
| `POST /api/users`, `GET /api/users/me` | anyone | own profile; email and role come from the token |
| `PUT /api/users/{id}/partner` | admin | links an association to its partner |
| `GET /api/notifications` after a pickup was scheduled | association | "Donation confirmed", created from a RabbitMQ event |
| `GET /api/users` | citizen | 403 |

### Impact Analytics (`/api/impact`), the shared service
| Do | Account | Result |
| --- | --- | --- |
| `GET /summary`, `/governorates` | anyone | kg saved, meals and CO2e |
| `GET /leaderboard` | donor | donor names read from Partner Registry |
| `POST /reports` with `{"period": "2026-12"}`, then download | admin | CSV file |
| `GET /reports` | citizen | 403 |

## 4. Demonstrations

**A service is stopped**

```powershell
docker compose stop donation-service
```
The citizen's order answers **503** "The Donation Offer service is not available", and the basket stock does not change. The other services keep working. Then `docker compose start donation-service`.

**RabbitMQ is stopped**

```powershell
docker compose stop rabbitmq
```
A basket can still be collected: the event waits in the table `outbox_events` and Impact counts it once RabbitMQ is back.

**Load balancing**

```powershell
docker compose up -d --no-recreate --scale surprise-service=2
```
Eureka shows two instances of `SURPRISE`, and the Gateway sends the requests to each in turn.

## 5. Develop one service in the IDE

```powershell
.\start-all.ps1 -Build -Skip surprise   # everything except surprise, without containers for the services
```

Then run `SurpriseApplication` in IntelliJ: the default settings already point to the databases, Keycloak, RabbitMQ and Eureka of the project. Stop with `.\stop-all.ps1`. Run `docker compose stop` first if the complete Docker version is running: both use the same ports.

Tests of a service: `.\mvnw.cmd test` in its folder. Volunteer and Impact also need `docker compose up -d --wait postgres`; the integration tests of Surprise (`.\mvnw.cmd verify`) use the database of their own `compose.yaml`.

## 6. Who calls whom

| From | To | How | Why |
| --- | --- | --- | --- |
| Donation | Partner | OpenFeign | the donor must be verified |
| Matching | Donation | OpenFeign | read the offer, reserve and release stock |
| Matching | Partner | OpenFeign | the association must be verified |
| Matching | Volunteer | OpenFeign | find a driver, book and release the slot |
| Surprise | Donation | OpenFeign | check the offer, reserve and release stock |
| Impact | Partner | HTTP through Eureka | names of the donors |
| Donation | Matching | `offer.published` | automatic matching in the governorate |
| Matching | User | `match.confirmed`, `driver.assigned` | notifications |
| Matching | Impact | `delivery.completed` | statistics |
| Surprise | Impact | `basket.collected` | statistics |

The services call each other by their Eureka name, with their own Keycloak account (`donation-service`, `matching-service`, `surprise-service`: role `SERVICE`), so a user cannot use these internal operations.

# `context.md` — FoodRescue TN: Volunteer Driver Microservice (`MS5`)

---

## 1. Platform & Microservice Identity

- **Platform Name:** FoodRescue TN — a distributed web platform built to reduce edible food waste in Tunisia by connecting food donors (bakeries, restaurants, hotels, supermarkets) with verified associations/charities, volunteer drivers, and citizens[cite: 1, 3, 9].
- **Academic & Project Context:** Distributed Web Application (`AWD`, Class `4DAS_12`, Academic Year `2026–2027`) at ESPRIT School of Engineering, supervised by Badiaa Bouhdid[cite: 2, 93].
- **Target Microservice:** Volunteer Driver Service (`MS5`)[cite: 2, 68].
- **Service Owner:** Rayen Ghileb[cite: 2, 93].
- **Repository Directory:** `Backend/microservices/volunteer`.
- **Core Domain Question:** *"Who transports it?"*[cite: 27, 28].
- **Core Responsibilities:**
  - Register and manage volunteer driver profiles (`DriverProfile`) linked to Keycloak user accounts[cite: 29, 42, 43].
  - Register and manage driver vehicles (`Vehicle`), including vehicle type, weight capacity in kilograms, refrigeration capability, and active status[cite: 29, 42, 43].
  - Manage non-overlapping driver availability time windows (`AvailabilitySlot`) with `FREE` and `BOOKED` states[cite: 29, 42, 43].
  - Record driver GPS coordinate updates (`DriverLocation`) and maintain location history to query each driver's latest position[cite: 29, 42, 43].
  - Store post-delivery driver ratings and reviews (`DriverReview`) submitted by associations or donors[cite: 17, 29, 42, 43].
  - Expose synchronous candidate driver lookup (`GET /api/drivers/available?lat=&lng=`) for the Matching & Pickup Service (`MS2`)[cite: 29, 43, 56, 90].

---

## 2. Ecosystem Architecture & Service Boundaries

### 2.1 System Topology
FoodRescue TN is partitioned into **6 autonomous business microservices**, **1 shared User & Notification service**, and **shared Spring Cloud / infrastructure components**, with an Angular frontend (`Leaflet`, `Chart.js`) communicating exclusively over HTTPS with Bearer JWTs through the **Spring Cloud API Gateway**[cite: 1, 66, 67, 104]:

| Service ID | Microservice Name | Owner | Datastore | Primary Domain Responsibility |
| :--- | :--- | :--- | :--- | :--- |
| **MS1** | **Donation Offer** (`donation`)[cite: 1, 28] | Malek Hammami[cite: 2, 28] | MongoDB[cite: 1, 28] | Surplus offers, food items, pickup locations, photos, and authoritative stock reservations[cite: 1, 27, 95]. |
| **MS2** | **Matching & Pickup** (`matching`)[cite: 1, 28] | Med Lotfi Sherif[cite: 2, 93] | PostgreSQL + PostGIS[cite: 1, 28] | Association needs, geographic nearest-association matching, pickup scheduling, driver assignment, and delivery status tracking[cite: 1, 28, 95]. |
| **MS3** | **Partner Registry & Trust** (`partner`)[cite: 1, 28] | Salma Boubakri[cite: 2, 28] | PostgreSQL[cite: 1, 28] | Donor & association profiles, branches, admin verification, food-safety checklists, and partner reviews[cite: 1, 28, 95]. |
| **MS4** | **Impact Analytics** (`impact`)[cite: 1, 28] | Yasmine Ben Abdelkader[cite: 2, 28] | PostgreSQL (+ Redis / optional FastAPI)[cite: 1, 28, 32] | Event ledger, conversion factors, saved kg, estimated meals, avoided $\text{CO}_2\text{e}$, governorate/donor dashboards, reports, and demand forecasts[cite: 1, 29, 95]. |
| **MS5** | **Volunteer Driver** (`volunteer`)[cite: 1, 28] | Rayen Ghileb[cite: 2, 28] | PostgreSQL[cite: 1, 28] | Driver profiles, vehicles, availability slots, GPS location history, driver reviews, and candidate driver search[cite: 1, 29, 43]. |
| **MS6** | **Surprise Basket Marketplace** (`surprise`)[cite: 1, 28] | Mohamed Fadhel[cite: 2, 28] | PostgreSQL (target report/spec) / MongoDB (README/arch diagram)[cite: 1, 28, 30, 91] | Discounted citizen surprise baskets, orders, hashed pickup codes, and simulated payments[cite: 1, 30, 95]. |
| **COMMON** | **User & Auth + Notification**[cite: 28, 44] | Whole Team[cite: 2, 28] | Keycloak + PostgreSQL[cite: 44, 68] | Identity/credentials/JWT in Keycloak; app profiles, notification preferences, device tokens, and email/push alerts in PostgreSQL[cite: 1, 44, 45]. |

- **Shared Infrastructure:** Spring Cloud API Gateway, Netflix Eureka (Service Discovery), Spring Cloud Config Server (Centralized Configuration), Keycloak (OAuth2 / OIDC Identity & JWT Issuer), RabbitMQ (Asynchronous Event Bus), and Docker / Docker Compose[cite: 1, 31, 66, 73].
- **Repository Baseline Status:** `Backend/microservices/volunteer` currently contains an initial Spring Boot project skeleton. All API contracts and infrastructure topologies are approved target designs and are not yet Swagger-verified[cite: 1, 89, 102].

### 2.2 Strict Bounded-Context Rules (What `MS5` MUST and MUST NOT Do)
1. **MS5 Supplies Candidates Only — It Does NOT Schedule Pickups or Track Deliveries:**
   - Volunteer Driver (`MS5`) manages driver profiles, vehicles, availability slots, locations, and reviews[cite: 29, 43].
   - Matching & Pickup (`MS2`) owns `AssociationNeed`, `DonationMatch`, `Pickup`, `DriverAssignment`, and `PickupStatusEvent` (`SCHEDULED` $\rightarrow$ `ASSIGNED` $\rightarrow$ `IN_TRANSIT` $\rightarrow$ `DELIVERED` / `FAILED` / `CANCELLED`)[cite: 37, 38, 95].
   - When a driver views assigned pickups or confirms pickup/delivery in the Angular frontend, the API Gateway routes `/api/pickups?driverId=` and `PATCH /api/pickups/{id}/status` directly to **MS2 (`Matching & Pickup`)**, **not** to MS5[cite: 1, 17, 89, 112].
2. **Artifact Reconciliation Note (Draft Presentation vs. Ratified V2 Design):**
   - An earlier Session 4 presentation slide (`Slide 23`) showed a draft `Assignment` entity, `POST /api/assignments/{id}/accept`, and `DriverAssigned` / `DeliveryCompleted` RabbitMQ events inside MS5[cite: 104].
   - **Ignore that early draft.** The ratified Technical Design Report (`Section 4.3.5`, `Section 5.5`, `Chapter 6`), Technical Specification Outline v2.0 (`Section 02`, `Section 04.5`, `Section 06`), API Contracts V2, Service Dependency Diagram, and Fixed UML Class Diagrams establish definitively that:
     - MS5 owns **exclusively 5 entities**: `DriverProfile`, `Vehicle`, `AvailabilitySlot`, `DriverLocation`, and `DriverReview`[cite: 42, 43, 95, 109].
     - MS5 has **zero outbound synchronous REST calls** to other services[cite: 52, 53, 92].
     - MS5 **neither publishes nor consumes RabbitMQ events**; `MatchConfirmed` and `DeliveryCompleted` are published by **Matching & Pickup (`MS2`)**[cite: 53, 58, 90].
3. **Database-per-Service & No Cross-Service Foreign Keys:**
   - MS5 reads and writes **only** its own PostgreSQL database[cite: 1, 34, 71].
   - Never create SQL foreign keys referencing external services (`userId`, `pickupId`, `reviewerUserId`), and never execute cross-service SQL joins[cite: 34, 42, 43].
4. **No Credentials or Passwords in MS5:**
   - Keycloak manages all user registration, passwords, and role assignments[cite: 44, 45, 77]. MS5 never stores passwords or user credentials[cite: 20, 44].

---

## 3. End-to-End Business Workflows Involving `MS5`

### 3.1 Charity Rescue Flow (Steps Involving Volunteer Driver)
1. **Driver Onboarding & Availability Declaration (`FR1`, `FR10`, `US-07`):**
   - A user registers/logs in via Keycloak with role `DRIVER`[cite: 16, 45, 78].
   - The driver creates their `DriverProfile` (`POST /api/drivers`), registers at least one `Vehicle`, posts their current GPS location (`DriverLocation`), and declares non-overlapping `FREE` `AvailabilitySlot` windows (`PUT /api/drivers/{id}/availability`)[cite: 17, 23, 42, 43, 89].
2. **Offer Publication & Charity Match (`FR4`, `FR7`, `FR8`):**
   - A verified donor publishes surplus food in `MS1` (`OfferPublished`), `MS2` matches it with the nearest compatible association using PostGIS, reserves stock in `MS1`, and the association accepts the match[cite: 16, 17, 57, 59].
3. **Candidate Driver Discovery & Slot Booking (`FR11`, `US-08`):**
   - `MS2` (`Matching & Pickup`) synchronously calls `GET /api/drivers/available?lat=&lng=` on `MS5` to retrieve available candidate drivers within `maxTravelKm` of the donor's pickup coordinates[cite: 17, 43, 56, 57].
   - `MS2` selects a driver, books their `AvailabilitySlot` (`FREE` $\rightarrow$ `BOOKED`) in `MS5`, creates a `DriverAssignment` (`ACTIVE`) and `Pickup` (`ASSIGNED`) in `MS2`, and publishes `MatchConfirmed(eventId, matchId, associationId, driverId)` to RabbitMQ[cite: 17, 23, 37, 38, 58, 59].
   - The Common Notification Service consumes `MatchConfirmed` and notifies both the association and the assigned driver[cite: 57, 58, 59].
4. **Collection, Delivery & Cancellation Compensation (`FR12`, `US-08`):**
   - The driver queries `GET /api/pickups?driverId=` and updates pickup status (`IN_TRANSIT` $\rightarrow$ `DELIVERED`) on `MS2` (`PATCH /api/pickups/{id}/status`)[cite: 1, 17, 89].
   - If a match/pickup is cancelled before completion, `MS2` releases the driver's booked slot back to `FREE` in `MS5`[cite: 23, 43].
5. **Post-Delivery Rating (`FR14`):**
   - After delivery completes, the association or donor submits a driver rating (`1–5`) on `MS5` referencing `pickupId`[cite: 17, 23, 42, 43].

---

## 4. Technology Stack & Spring Boot Conventions

- **Java Version:** Java 17[cite: 1, 104].
- **Framework:** Spring Boot 3.x[cite: 32, 66, 104].
- **Core Spring Starters & Libraries:**
  - `spring-boot-starter-web` (REST controllers, Jackson JSON serialization)[cite: 1, 32].
  - `spring-boot-starter-data-jpa` (Hibernate ORM, JPA repositories)[cite: 1, 32].
  - `spring-boot-starter-validation` (Jakarta Bean Validation `@NotNull`, `@Min`, `@Max`, `@DecimalMin`, etc.)[cite: 53].
  - `spring-boot-starter-security` + `spring-boot-starter-oauth2-resource-server` (Keycloak JWT validation & RBAC)[cite: 1, 69, 77].
  - `spring-cloud-starter-netflix-eureka-client` (Service registration & discovery)[cite: 1, 32, 70].
  - `spring-cloud-starter-config` (Centralized external configuration)[cite: 1, 32, 70].
  - `springdoc-openapi-starter-webmvc-ui` (OpenAPI 3 / Swagger UI documentation)[cite: 1, 23, 32].
  - `org.postgresql:postgresql` (PostgreSQL JDBC driver)[cite: 1, 32].
  - `org.flywaydb:flyway-core` (Recommended for deterministic execution of PostgreSQL `btree_gist` exclusion constraints and indexes)[cite: 31, 43].
  - `spring-boot-starter-test`, `spring-security-test`, and Testcontainers (`postgresql`) for integration testing[cite: 1, 23].
- **Data Representation Standards:**
  - **Primary Keys & External IDs:** `java.util.UUID` everywhere[cite: 34].
  - **Dates & Times:** `java.time.OffsetDateTime` (or `Instant`) serialized as ISO-8601 with timezone (`TIMESTAMPTZ` in PostgreSQL)[cite: 34].
  - **Weights & Capacities:** `java.math.BigDecimal` expressed in kilograms (`NUMERIC(10, 2)`)[cite: 34, 42, 109].
  - **Distances:** Integers in kilometers (`maxTravelKm`) or floating-point kilometers/meters in search responses.

---

## 5. Complete Domain Model & PostgreSQL Schema

### 5.1 Entity Relationship Summary
All 5 entities reside in a dedicated PostgreSQL database (e.g., `foodrescue_volunteer`)[cite: 31, 34, 42, 43]:
- `DriverProfile` (`1`) $\longleftrightarrow$ (`0..*`) `Vehicle` (composition; FK `driver_id` $\rightarrow$ `driver_profile.id`)[cite: 42, 109].
- `DriverProfile` (`1`) $\longleftrightarrow$ (`0..*`) `AvailabilitySlot` (composition; FK `driver_id` $\rightarrow$ `driver_profile.id`)[cite: 42, 109].
- `DriverProfile` (`1`) $\longleftrightarrow$ (`0..*`) `DriverLocation` (composition; FK `driver_id` $\rightarrow$ `driver_profile.id`)[cite: 42, 109].
- `DriverProfile` (`1`) $\longleftrightarrow$ (`0..*`) `DriverReview` (composition; FK `driver_id` $\rightarrow$ `driver_profile.id`)[cite: 42, 109].

### 5.2 Entity & Column Specifications

#### 1. `DriverProfile` $\rightarrow$ Table `driver_profile`
| Attribute | Java Type | SQL Type | Constraints & Business Rules |
| :--- | :--- | :--- | :--- |
| `id`[cite: 42, 109] | `UUID`[cite: 42, 109] | `UUID PRIMARY KEY`[cite: 34, 43] | Auto-generated UUID[cite: 34]. |
| `userId`[cite: 42, 109] | `UUID`[cite: 42, 109] | `UUID NOT NULL UNIQUE`[cite: 43, 45] | Keycloak `sub` claim; plain identifier, **no SQL FK**[cite: 43, 45]. One profile per driver user (`409` on duplicate). |
| `verificationStatus`[cite: 42, 109] | `VerificationStatus` (Enum)[cite: 40, 42] | `VARCHAR(20) NOT NULL`[cite: 42] | Allowed values: `PENDING`, `VERIFIED`, `REJECTED` (default `PENDING`)[cite: 40]. Protected by `CHECK` constraint[cite: 38, 40]. |
| `maxTravelKm`[cite: 42, 109] | `Integer`[cite: 42, 109] | `INTEGER NOT NULL`[cite: 42] | Maximum radius (in km) the driver is willing to travel for a pickup; `CHECK (max_travel_km > 0)`[cite: 17, 43]. |

#### 2. `Vehicle` $\rightarrow$ Table `vehicle`
| Attribute | Java Type | SQL Type | Constraints & Business Rules |
| :--- | :--- | :--- | :--- |
| `id`[cite: 42, 109] | `UUID`[cite: 42, 109] | `UUID PRIMARY KEY`[cite: 34, 43] | Auto-generated UUID[cite: 34]. |
| `driver` (`driverId`) | `DriverProfile` (`UUID`)[cite: 42] | `UUID NOT NULL REFERENCES driver_profile(id) ON DELETE CASCADE`[cite: 42] | Owning driver profile[cite: 42, 109]. |
| `type`[cite: 42, 109] | `String`[cite: 42, 109] | `VARCHAR(50) NOT NULL`[cite: 42] | Vehicle category (e.g., `BICYCLE`, `MOTORCYCLE`, `CAR`, `VAN`, `TRUCK`)[cite: 29, 43]. |
| `capacityKg`[cite: 42, 109] | `BigDecimal`[cite: 34, 42] | `NUMERIC(10, 2) NOT NULL`[cite: 42, 109] | Maximum food load in kg; `CHECK (capacity_kg > 0)`[cite: 34, 42]. |
| `refrigerated`[cite: 42, 109] | `Boolean`[cite: 42, 109] | `BOOLEAN NOT NULL DEFAULT FALSE`[cite: 42] | Indicates cold-chain capability for perishable food[cite: 29, 42]. |
| `active`[cite: 42, 109] | `Boolean`[cite: 42, 109] | `BOOLEAN NOT NULL DEFAULT TRUE`[cite: 42] | Only drivers with at least one `active = true` vehicle are eligible for candidate search. |

#### 3. `AvailabilitySlot` $\rightarrow$ Table `availability_slot`
| Attribute | Java Type | SQL Type | Constraints & Business Rules |
| :--- | :--- | :--- | :--- |
| `id`[cite: 42, 109] | `UUID`[cite: 42, 109] | `UUID PRIMARY KEY`[cite: 34, 43] | Auto-generated UUID[cite: 34]. |
| `driver` (`driverId`) | `DriverProfile` (`UUID`)[cite: 42] | `UUID NOT NULL REFERENCES driver_profile(id) ON DELETE CASCADE`[cite: 42] | Owning driver profile[cite: 42, 109]. |
| `startsAt`[cite: 42, 109] | `OffsetDateTime`[cite: 34, 42] | `TIMESTAMPTZ NOT NULL`[cite: 34, 43] | Start of availability window. |
| `endsAt`[cite: 42, 109] | `OffsetDateTime`[cite: 34, 42] | `TIMESTAMPTZ NOT NULL`[cite: 34, 43] | End of availability window; `CHECK (ends_at > starts_at)`. |
| `status`[cite: 42, 109] | `SlotStatus` (Enum) | `VARCHAR(20) NOT NULL DEFAULT 'FREE'` | Allowed values: `FREE`, `BOOKED`. Protected by `CHECK` constraint[cite: 38, 43]. |
| *(Constraint)* | — | `EXCLUDE USING gist (driver_id WITH =, tstzrange(starts_at, ends_at) WITH &&)`[cite: 43] | **Mandatory DB exclusion constraint** preventing overlapping slots for the same driver (`409 Conflict` on violation). |

#### 4. `DriverLocation` $\rightarrow$ Table `driver_location`
| Attribute | Java Type | SQL Type | Constraints & Business Rules |
| :--- | :--- | :--- | :--- |
| `id`[cite: 42, 109] | `UUID`[cite: 42, 109] | `UUID PRIMARY KEY`[cite: 34, 43] | Auto-generated UUID[cite: 34]. |
| `driver` (`driverId`) | `DriverProfile` (`UUID`)[cite: 42] | `UUID NOT NULL REFERENCES driver_profile(id) ON DELETE CASCADE`[cite: 42] | Owning driver profile[cite: 42, 109]. |
| `latitude`[cite: 42, 109] | `Double`[cite: 42, 109] | `DOUBLE PRECISION NOT NULL`[cite: 42, 109] | WGS84 latitude (`-90.0` to `90.0`)[cite: 42, 109]. |
| `longitude`[cite: 42, 109] | `Double`[cite: 42, 109] | `DOUBLE PRECISION NOT NULL`[cite: 42, 109] | WGS84 longitude (`-180.0` to `180.0`)[cite: 42, 109]. |
| `updatedAt`[cite: 42, 109] | `OffsetDateTime`[cite: 34, 42] | `TIMESTAMPTZ NOT NULL`[cite: 34, 43] | Timestamp of GPS ping; the latest row (`ORDER BY updated_at DESC LIMIT 1`) represents the driver's current position[cite: 43]. |
| *(Index)*[cite: 43] | — | `INDEX idx_driver_location_latest ON driver_location (driver_id, updated_at DESC)`[cite: 43] | **Mandatory composite index** for fast latest-location lookup during candidate search[cite: 43]. |

#### 5. `DriverReview` $\rightarrow$ Table `driver_review`
| Attribute | Java Type | SQL Type | Constraints & Business Rules |
| :--- | :--- | :--- | :--- |
| `id`[cite: 42, 109] | `UUID`[cite: 42, 109] | `UUID PRIMARY KEY`[cite: 34, 43] | Auto-generated UUID[cite: 34]. |
| `driver` (`driverId`) | `DriverProfile` (`UUID`)[cite: 42] | `UUID NOT NULL REFERENCES driver_profile(id) ON DELETE CASCADE`[cite: 42] | Reviewed driver profile[cite: 42, 109]. |
| `pickupId`[cite: 42, 109] | `UUID`[cite: 42, 109] | `UUID NOT NULL`[cite: 42, 43] | External identifier of the pickup in `MS2` (`Matching & Pickup`); **not a SQL FK**[cite: 43, 48]. |
| `reviewerUserId`[cite: 42, 109] | `UUID`[cite: 42, 109] | `UUID NOT NULL`[cite: 42, 43] | External Keycloak `sub` of the association/donor reviewer; **not a SQL FK**[cite: 43, 45]. |
| `score`[cite: 42, 109] | `Integer`[cite: 42, 109] | `INTEGER NOT NULL`[cite: 42, 43] | Rating value; `CHECK (score BETWEEN 1 AND 5)`[cite: 43]. |
| `comment`[cite: 104] | `String`[cite: 104] | `TEXT`[cite: 104] | Optional qualitative review note[cite: 104]. |
| `createdAt`[cite: 42, 109] | `OffsetDateTime`[cite: 34, 42] | `TIMESTAMPTZ NOT NULL`[cite: 34, 43] | Timestamp when review was recorded[cite: 42, 43]. |
| *(Constraint)*[cite: 43] | — | `UNIQUE (pickup_id, reviewer_user_id)`[cite: 43] | Prevents reviewing the same driver twice for the same pickup by the same reviewer (`409 Conflict` on violation). |

### 5.3 PostgreSQL DDL Initialization Script (`V1__init_volunteer_schema.sql`)
Use this exact schema for Flyway or `spring.sql.init`[cite: 38, 42, 43, 104]:

```sql
CREATE EXTENSION IF NOT EXISTS btree_gist;

CREATE TABLE driver_profile (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL UNIQUE,
    verification_status VARCHAR(20) NOT NULL DEFAULT 'PENDING'
        CHECK (verification_status IN ('PENDING', 'VERIFIED', 'REJECTED')),
    max_travel_km INTEGER NOT NULL CHECK (max_travel_km > 0)
);

CREATE TABLE vehicle (
    id UUID PRIMARY KEY,
    driver_id UUID NOT NULL REFERENCES driver_profile(id) ON DELETE CASCADE,
    type VARCHAR(50) NOT NULL,
    capacity_kg NUMERIC(10, 2) NOT NULL CHECK (capacity_kg > 0),
    refrigerated BOOLEAN NOT NULL DEFAULT FALSE,
    active BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE TABLE availability_slot (
    id UUID PRIMARY KEY,
    driver_id UUID NOT NULL REFERENCES driver_profile(id) ON DELETE CASCADE,
    starts_at TIMESTAMPTZ NOT NULL,
    ends_at TIMESTAMPTZ NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'FREE'
        CHECK (status IN ('FREE', 'BOOKED')),
    CONSTRAINT chk_slot_time_order CHECK (ends_at > starts_at),
    CONSTRAINT no_overlapping_driver_slots
        EXCLUDE USING gist (driver_id WITH =, tstzrange(starts_at, ends_at) WITH &&)
);

CREATE TABLE driver_location (
    id UUID PRIMARY KEY,
    driver_id UUID NOT NULL REFERENCES driver_profile(id) ON DELETE CASCADE,
    latitude DOUBLE PRECISION NOT NULL CHECK (latitude BETWEEN -90.0 AND 90.0),
    longitude DOUBLE PRECISION NOT NULL CHECK (longitude BETWEEN -180.0 AND 180.0),
    updated_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX idx_driver_location_latest
    ON driver_location (driver_id, updated_at DESC);

CREATE TABLE driver_review (
    id UUID PRIMARY KEY,
    driver_id UUID NOT NULL REFERENCES driver_profile(id) ON DELETE CASCADE,
    pickup_id UUID NOT NULL,
    reviewer_user_id UUID NOT NULL,
    score INTEGER NOT NULL CHECK (score BETWEEN 1 AND 5),
    comment TEXT,
    created_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT uq_driver_review_pickup_reviewer UNIQUE (pickup_id, reviewer_user_id)
);
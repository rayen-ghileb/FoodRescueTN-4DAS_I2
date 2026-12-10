# Workshop execution verification

Executed on **4 December 2026**, Africa/Lagos. Scope selected by the user: **FoodRescue: Eureka + Surprise**.

## Build and automated tests

Both `Backend/eureka` and `Backend/microservices/surprise` completed `mvn -B -ntp clean verify` with **BUILD SUCCESS**. Java 17.0.8, Spring Boot 4.1.2, Spring Cloud 2025.1.4.

| Test group | Tests | Failures | Errors | Skipped |
| --- | ---: | ---: | ---: | ---: |
| Eureka | 1 | 0 | 0 | 0 |
| Surprise unit | 4 | 0 | 0 | 0 |
| Surprise integration | 6 | 0 | 0 | 0 |
| Total | 11 | 0 | 0 | 0 |

The Eureka test verifies its dashboard/empty registry without self-registration. Surprise retains its existing schema/persistence/Hello tests and adds custom schema health UP/missing-table/unavailable-database cases, live Actuator health/info/HTTP metrics and the default-mode logger exposure restriction.

## Live verification

- Eureka ran on **8761** and served its dashboard and JSON registry.
- Surprise ran on **8086** and **8087**, registered as `Surprise:8086` and `Surprise:8087` under **SURPRISE**.
- Both Hello endpoints returned HTTP 200 and exactly `hello im surprise busket`.
- Both Actuator health endpoints returned UP, with PostgreSQL and the five-table custom schema check UP.
- Info returned the service name, version, description and FoodRescue TN team name. Registered status/health URLs point to each instance's `/actuator/info` and `/actuator/health`.
- JVM memory metrics and HTTP request metrics returned HTTP 200; the status:200 filter was verified.
- POST to the service logger returned 204; GET confirmed DEBUG. The previous configured level was restored afterward.
- Only the dedicated native PostgreSQL cluster on port **5546** was stopped. Both health endpoints returned **503 DOWN**; Hello still returned **200**. Eureka showed **DOWN (2)**.
- The database was restarted. After asynchronous registry/health refresh, both health endpoints and Eureka returned to **UP** without restarting either service process.
- All **78 unrelated files** matched their SHA-256 baseline. No other student's microservice was changed. Existing entity classes and migration files were preserved.

Recovery is not instantaneous: the discovery health component can temporarily retain Eureka's previous DOWN state until its next update. The verifier waits for that asynchronous recovery rather than treating the first post-restart response as a failure. Self-preservation stays enabled, so a low-renewal banner can appear in this small demo even when both instances are UP.

## Worksheet metrics snapshot

On the 8086 instance, the unfiltered `http.server.requests` sample at verification time reported:

- COUNT: **28.0**
- TOTAL_TIME: **8.486415099999999 seconds**
- MAX: **6.0517042 seconds**, for the retained metric time window

These are an observed snapshot, not fixed expected values. Later requests change the numbers. `tag=status:200` selects HTTP 200 responses; add the Hello URI tag to isolate that endpoint. See [machine-readable evidence](docs/workshop-verification.json).

## Screenshots

Two registered instances:

![Eureka showing SURPRISE UP with two instances](../../eureka/docs/eureka-up-two-instances.jpg)

During the database outage:

![Eureka showing both Surprise instances DOWN](../../eureka/docs/eureka-database-down.jpg)

After recovery:

![Eureka showing both Surprise instances UP again](../../eureka/docs/eureka-recovered.jpg)

## Limits and current state

Docker's engine was not used; verification used the existing isolated native PostgreSQL instance. PostgreSQL, Eureka and both Surprise processes were left running with the database recovered and logger configuration restored. The Eureka browser tab was left open. Existing PostgreSQL on 5432 was not stopped.

The JobBoard archive's Node.js/Python and other example services are outside the selected FoodRescue scope. Remaining team members' names are not supplied and were not invented. No workshop changes were committed or pushed.

Follow [WORKSHOP.md](WORKSHOP.md) to repeat the exercise and [the server README](../../eureka/README.md) for server configuration.

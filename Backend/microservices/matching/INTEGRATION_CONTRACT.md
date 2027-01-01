# Matching & Pickup — future integration contracts

> **Done.** This was the plan before the integration. The current state is in [README.md](README.md).

**Standalone milestone:** implemented locally. These interfaces require agreement and test credentials from the other service owners before integration.

| Direction | Recommended synchronous contract | Needed response | Failure handling |
|---|---|---|---|
| Matching → Donation Offer | `GET /api/offers/{id}`, then reserve/lock offer | Offer ID, category, available quantity, pickup window, location, status | Reject expired/unavailable offers; timeouts/retries; prevent duplicate booking |
| Matching → Partner Registry | Search nearby verified associations and check capacity | Association ID, accepted category, capacity, coordinates, trust/verification | Do not create confirmed match without eligibility confirmation |
| Matching → Volunteer Driver | Look up available nearby driver, reserve slot | Driver ID, vehicle capacity, availability, confirmation | Retry/reassign on rejection or unavailable driver |

**Note:** These URIs are proposals, not claims that teammates already implemented them. Confirm exact routes, payloads, status codes and auth with each owner.

## Planned RabbitMQ events

- **Consumed:** `OfferPublished` (offer info), possibly `OfferCancelled`, `DriverAssignmentAccepted`/`DriverAssignmentRejected`.
- **Produced:** `MatchConfirmed`, `MatchCancelled`, `DriverAssigned`, `DeliveryCompleted`, `PickupCancelled`.
- Include event ID, version, occurredAt, aggregate ID, correlation ID and enough metadata for idempotent processing.
- The current `matching_outbox` records payloads transactionally but does **not** publish to RabbitMQ.

## Integration tasks still required

1. Replace **local candidate lookup** with the Partner Registry API/replicated event-backed read model, and establish capacity reservation semantics. Use PostGIS only for data you legally own/cache as a read model.
2. Validate actual offers and lock/reserve inventory atomically with Donation Offer Service; clarify compensating actions after downstream failures.
3. Validate driver identities, availability and vehicle capacity with Volunteer Driver Service; support acceptance and rejection events.
4. Add Spring Security + Keycloak resource server authentication. Derive actor IDs from verified JWTs; remove untrusted identity headers.
5. Add RabbitMQ publisher/consumer(s) + outbox relay, publisher confirmations, duplicate detection, retry/dead-letter policy and tracing.
6. Replace `ddl-auto=update` with migrations, document configured ports and secrets, secure Swagger in shared environments.
7. Run contract tests and an end-to-end demo through the API Gateway/Angular after teammates finish.

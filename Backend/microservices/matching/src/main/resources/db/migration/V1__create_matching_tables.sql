-- IF NOT EXISTS: databases created by Hibernate before Flyway already have these tables.
CREATE TABLE IF NOT EXISTS donation_matches (
    id UUID PRIMARY KEY,
    offer_id UUID NOT NULL,
    association_id UUID NOT NULL,
    quantity_kg NUMERIC(12, 2) NOT NULL,
    status VARCHAR(32) NOT NULL,
    matched_at TIMESTAMP(6) NOT NULL,
    distancem INTEGER
);

CREATE TABLE IF NOT EXISTS pickups (
    id UUID PRIMARY KEY,
    match_id UUID NOT NULL UNIQUE REFERENCES donation_matches (id),
    scheduled_at TIMESTAMP(6) NOT NULL,
    status VARCHAR(32) NOT NULL,
    delivered_at TIMESTAMP(6)
);

CREATE TABLE IF NOT EXISTS driver_assignments (
    id UUID PRIMARY KEY,
    pickup_id UUID NOT NULL REFERENCES pickups (id),
    driver_id UUID NOT NULL,
    assigned_at TIMESTAMP(6) NOT NULL,
    status VARCHAR(32) NOT NULL
);

CREATE TABLE IF NOT EXISTS pickup_status_history (
    id UUID PRIMARY KEY,
    pickup_id UUID NOT NULL REFERENCES pickups (id),
    old_status VARCHAR(32),
    new_status VARCHAR(32) NOT NULL,
    changed_by VARCHAR(100) NOT NULL,
    changed_at TIMESTAMP(6) NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_pickup_history ON pickup_status_history (pickup_id);

CREATE TABLE IF NOT EXISTS matching_outbox (
    id UUID PRIMARY KEY,
    event_type VARCHAR(64) NOT NULL,
    aggregate_id UUID NOT NULL,
    payload VARCHAR(4000) NOT NULL,
    created_at TIMESTAMP(6) NOT NULL,
    published BOOLEAN NOT NULL
);

-- Only used by the "local" profile
CREATE TABLE IF NOT EXISTS local_association_candidates (
    id UUID PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    accepted_category VARCHAR(255) NOT NULL,
    available_capacity_kg NUMERIC(12, 2) NOT NULL,
    latitude DOUBLE PRECISION NOT NULL,
    longitude DOUBLE PRECISION NOT NULL,
    verified BOOLEAN NOT NULL
);

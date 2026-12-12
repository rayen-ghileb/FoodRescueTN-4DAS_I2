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

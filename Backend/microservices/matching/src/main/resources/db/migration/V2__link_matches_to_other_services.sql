-- Partner Registry uses numeric ids. Existing UUID values are kept as text.
ALTER TABLE donation_matches ALTER COLUMN association_id TYPE VARCHAR(64) USING association_id::text;

ALTER TABLE donation_matches
    ADD COLUMN donor_partner_id VARCHAR(64),
    ADD COLUMN governorate VARCHAR(50),
    ADD COLUMN food_category VARCHAR(100),
    ADD COLUMN reservation_id VARCHAR(64),
    ADD COLUMN pickup_latitude DOUBLE PRECISION,
    ADD COLUMN pickup_longitude DOUBLE PRECISION;

-- Availability slot booked in the Volunteer Driver service, and Keycloak account of the driver
ALTER TABLE driver_assignments
    ADD COLUMN slot_id UUID,
    ADD COLUMN driver_user_id UUID;

-- Events recorded before RabbitMQ was connected use an older format: they are not sent.
UPDATE matching_outbox SET published = TRUE;
CREATE INDEX idx_matching_outbox_pending ON matching_outbox (created_at) WHERE NOT published;

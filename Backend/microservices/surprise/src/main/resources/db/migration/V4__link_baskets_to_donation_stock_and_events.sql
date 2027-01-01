-- What a basket is made of: one food item of a donation offer, and how many kg of it.
-- Baskets created before this version have no item: they are sold without touching the offer.
ALTER TABLE surprise_baskets
    ADD COLUMN food_item_id VARCHAR(64),
    ADD COLUMN weight_kg NUMERIC(10, 3) CHECK (weight_kg > 0),
    ADD COLUMN donor_partner_id VARCHAR(64),
    ADD COLUMN food_category VARCHAR(100);

-- Reservation made in the Donation service for this order.
ALTER TABLE basket_orders
    ADD COLUMN reservation_id VARCHAR(64);

-- Events are saved with the business change, then sent to RabbitMQ.
CREATE TABLE outbox_events (
    id UUID PRIMARY KEY,
    routing_key VARCHAR(100) NOT NULL,
    payload TEXT NOT NULL,
    created_at TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    published_at TIMESTAMP(6) WITH TIME ZONE
);

CREATE INDEX idx_outbox_events_pending ON outbox_events (created_at) WHERE published_at IS NULL;

-- Stock lets the service refuse orders larger than what is left (no overselling).
ALTER TABLE surprise_baskets
    ADD COLUMN quantity_available INTEGER NOT NULL DEFAULT 0 CHECK (quantity_available >= 0);

-- Used to filter baskets by location: GET /api/surprise-baskets?governorate=Tunis
ALTER TABLE surprise_baskets
    ADD COLUMN governorate VARCHAR(100);

CREATE INDEX idx_basket_orders_buyer_user_id ON basket_orders (buyer_user_id);

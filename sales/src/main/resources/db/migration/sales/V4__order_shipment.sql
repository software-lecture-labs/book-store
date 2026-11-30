-- ORD-12: the courier and tracking number recorded when an order ships. Both are empty for orders
-- shipped without them (and for every order before this migration); one is never set without the other.
ALTER TABLE orders ADD COLUMN carrier VARCHAR(60);
ALTER TABLE orders ADD COLUMN tracking_number VARCHAR(40);
ALTER TABLE orders ADD CONSTRAINT ck_orders_shipment
    CHECK ((carrier IS NULL AND tracking_number IS NULL) OR (carrier IS NOT NULL AND tracking_number IS NOT NULL));

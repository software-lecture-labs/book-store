-- ORD-12: the courier and tracking number recorded when an order ships. Both are empty for orders
-- shipped before this migration; since then an order ships only with both (Order.ship). One is never set
-- without the other.
ALTER TABLE orders ADD COLUMN carrier VARCHAR(60);
ALTER TABLE orders ADD COLUMN tracking_number VARCHAR(40);
ALTER TABLE orders ADD CONSTRAINT ck_orders_shipment
    CHECK ((carrier IS NULL AND tracking_number IS NULL) OR (carrier IS NOT NULL AND tracking_number IS NOT NULL));

-- The status change to SHIPPED carries the courier and tracking number to the customer's notification
-- (ORD-9), so the outbox keeps them with the event.
ALTER TABLE order_outbox ADD COLUMN carrier VARCHAR(60);
ALTER TABLE order_outbox ADD COLUMN tracking_number VARCHAR(40);

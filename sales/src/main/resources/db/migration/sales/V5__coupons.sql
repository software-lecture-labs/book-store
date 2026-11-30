-- Book Store schema: sales module, version 5 (ORD-13).
--
-- Discount coupons, and on each order the coupon it used and the amount taken off the price of the
-- books. (Version 4 is taken by the open shipment tracking change.)

CREATE TABLE coupons (
    code        VARCHAR(20) PRIMARY KEY,
    percent_off INT         NOT NULL,
    last_day    DATE        NOT NULL,
    active      BOOLEAN     NOT NULL DEFAULT TRUE,
    CONSTRAINT ck_coupons_percent CHECK (percent_off BETWEEN 1 AND 90)
);

ALTER TABLE orders ADD COLUMN coupon_code VARCHAR(20);
ALTER TABLE orders ADD COLUMN discount DECIMAL(12, 2) NOT NULL DEFAULT 0;
ALTER TABLE orders ADD CONSTRAINT fk_orders_coupon FOREIGN KEY (coupon_code) REFERENCES coupons (code);
ALTER TABLE orders ADD CONSTRAINT ck_orders_discount CHECK (discount >= 0 AND (coupon_code IS NOT NULL OR discount = 0));

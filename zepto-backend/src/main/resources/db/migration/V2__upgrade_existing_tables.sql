-- V2: brings the baseline tables up to the current model without losing data.
--  * Audit columns (created_by, updated_by) and an optimistic-lock version on every table.
--  * Timestamps become NOT NULL; missing values are filled with the migration time (UTC).
--  * New business columns (lockout, soft delete, coupon limits, order totals and snapshots).
--  * Status values renamed: orders SHIPPED -> OUT_FOR_DELIVERY; payments PENDING -> CREATED,
--    CANCELLED -> FAILED.
-- Columns the code no longer uses (cart_items.price, cart_items.total_price, products.image_url,
-- payments.transaction_id) are kept, nullable, so nothing is lost; a later migration can drop them.

-- users ------------------------------------------------------------------------------------------
UPDATE users SET enabled = b'1' WHERE enabled IS NULL;
ALTER TABLE users
  MODIFY enabled bit(1) NOT NULL DEFAULT b'1',
  ADD COLUMN failed_login_attempts int NOT NULL DEFAULT 0,
  ADD COLUMN locked_until datetime(6) NULL,
  ADD COLUMN version bigint NOT NULL DEFAULT 0,
  ADD COLUMN created_by varchar(100) NULL,
  ADD COLUMN updated_by varchar(100) NULL;

-- vendors ----------------------------------------------------------------------------------------
UPDATE vendors SET pan_number = NULL WHERE pan_number = '';
ALTER TABLE vendors
  MODIFY pan_number varchar(255) NULL,
  ADD COLUMN deleted_at datetime(6) NULL,
  ADD COLUMN version bigint NOT NULL DEFAULT 0,
  ADD COLUMN created_by varchar(100) NULL,
  ADD COLUMN updated_by varchar(100) NULL;

-- categories -------------------------------------------------------------------------------------
UPDATE categories
  SET created_at = COALESCE(created_at, UTC_TIMESTAMP(6)),
      updated_at = COALESCE(updated_at, created_at, UTC_TIMESTAMP(6));
ALTER TABLE categories
  MODIFY created_at datetime(6) NOT NULL,
  MODIFY updated_at datetime(6) NOT NULL,
  MODIFY image_url varchar(500) NOT NULL,
  ADD COLUMN deleted_at datetime(6) NULL,
  ADD COLUMN version bigint NOT NULL DEFAULT 0,
  ADD COLUMN created_by varchar(100) NULL,
  ADD COLUMN updated_by varchar(100) NULL;

-- products ---------------------------------------------------------------------------------------
UPDATE products
  SET active = COALESCE(active, b'1'),
      created_at = COALESCE(created_at, UTC_TIMESTAMP(6)),
      updated_at = COALESCE(updated_at, created_at, UTC_TIMESTAMP(6));
ALTER TABLE products
  MODIFY active bit(1) NOT NULL DEFAULT b'1',
  MODIFY price decimal(10,2) NOT NULL,
  MODIFY discount_price decimal(10,2) NULL,
  MODIFY created_at datetime(6) NOT NULL,
  MODIFY updated_at datetime(6) NOT NULL,
  ADD COLUMN vendor_id bigint NULL,
  ADD COLUMN deleted_at datetime(6) NULL,
  ADD COLUMN version bigint NOT NULL DEFAULT 0,
  ADD COLUMN created_by varchar(100) NULL,
  ADD COLUMN updated_by varchar(100) NULL,
  ADD CONSTRAINT fk_products_vendor FOREIGN KEY (vendor_id) REFERENCES vendors (id);

-- inventory --------------------------------------------------------------------------------------
ALTER TABLE inventory
  ADD COLUMN low_stock_threshold int NOT NULL DEFAULT 10,
  ADD COLUMN version bigint NOT NULL DEFAULT 0,
  ADD COLUMN created_by varchar(100) NULL,
  ADD COLUMN updated_by varchar(100) NULL;

-- cart -------------------------------------------------------------------------------------------
ALTER TABLE cart
  ADD COLUMN coupon_code varchar(30) NULL,
  ADD COLUMN version bigint NOT NULL DEFAULT 0,
  ADD COLUMN created_by varchar(100) NULL,
  ADD COLUMN updated_by varchar(100) NULL;

-- cart_items: merge duplicate lines of one product into the oldest line, then make lines unique.
UPDATE cart_items keep
  JOIN (SELECT cart_id, product_id, MIN(id) AS keep_id, SUM(quantity) AS qty
          FROM cart_items GROUP BY cart_id, product_id HAVING COUNT(*) > 1) dup
    ON keep.id = dup.keep_id
  SET keep.quantity = dup.qty;
DELETE extra FROM cart_items extra
  JOIN (SELECT cart_id, product_id, MIN(id) AS keep_id
          FROM cart_items GROUP BY cart_id, product_id HAVING COUNT(*) > 1) dup
    ON extra.cart_id = dup.cart_id AND extra.product_id = dup.product_id AND extra.id <> dup.keep_id;
ALTER TABLE cart_items
  MODIFY price decimal(10,2) NULL,
  MODIFY total_price decimal(10,2) NULL,
  ADD COLUMN version bigint NOT NULL DEFAULT 0,
  ADD COLUMN created_by varchar(100) NULL,
  ADD COLUMN updated_by varchar(100) NULL,
  ADD CONSTRAINT uk_cart_items_cart_product UNIQUE (cart_id, product_id);

-- addresses --------------------------------------------------------------------------------------
UPDATE addresses
  SET created_at = COALESCE(created_at, UTC_TIMESTAMP(6)),
      updated_at = COALESCE(updated_at, created_at, UTC_TIMESTAMP(6));
ALTER TABLE addresses
  MODIFY created_at datetime(6) NOT NULL,
  MODIFY updated_at datetime(6) NOT NULL,
  ADD COLUMN version bigint NOT NULL DEFAULT 0,
  ADD COLUMN created_by varchar(100) NULL,
  ADD COLUMN updated_by varchar(100) NULL;

-- coupons ----------------------------------------------------------------------------------------
UPDATE coupons
  SET created_at = COALESCE(created_at, UTC_TIMESTAMP(6)),
      updated_at = COALESCE(updated_at, created_at, UTC_TIMESTAMP(6));
ALTER TABLE coupons
  RENAME COLUMN expiry_date TO expires_at,
  MODIFY maximum_discount decimal(10,2) NULL,
  MODIFY created_at datetime(6) NOT NULL,
  MODIFY updated_at datetime(6) NOT NULL,
  ADD COLUMN per_user_limit int NOT NULL DEFAULT 1,
  ADD COLUMN total_usage_limit int NULL,
  ADD COLUMN times_used int NOT NULL DEFAULT 0,
  ADD COLUMN version bigint NOT NULL DEFAULT 0,
  ADD COLUMN created_by varchar(100) NULL,
  ADD COLUMN updated_by varchar(100) NULL;

-- orders -----------------------------------------------------------------------------------------
ALTER TABLE orders
  MODIFY order_status enum('CANCELLED','CONFIRMED','DELIVERED','OUT_FOR_DELIVERY','PACKED',
    'PAYMENT_FAILED','PAYMENT_SUCCESS','PENDING_PAYMENT','REFUNDED','SHIPPED') NOT NULL,
  MODIFY delivery_address varchar(500) NOT NULL,
  ADD COLUMN subtotal decimal(10,2) NULL,
  ADD COLUMN discount_amount decimal(10,2) NOT NULL DEFAULT 0.00,
  ADD COLUMN coupon_code varchar(30) NULL,
  ADD COLUMN recipient_name varchar(100) NULL,
  ADD COLUMN payment_due_at datetime(6) NULL,
  ADD COLUMN cancelled_at datetime(6) NULL,
  ADD COLUMN cancellation_reason varchar(255) NULL,
  ADD COLUMN delivered_at datetime(6) NULL,
  ADD COLUMN created_at datetime(6) NULL,
  ADD COLUMN updated_at datetime(6) NULL,
  ADD COLUMN version bigint NOT NULL DEFAULT 0,
  ADD COLUMN created_by varchar(100) NULL,
  ADD COLUMN updated_by varchar(100) NULL;
UPDATE orders SET order_status = 'OUT_FOR_DELIVERY' WHERE order_status = 'SHIPPED';
UPDATE orders o JOIN users u ON u.id = o.user_id
  SET o.subtotal = o.total_amount,
      o.recipient_name = LEFT(CONCAT(u.first_name, ' ', u.last_name), 100),
      o.created_at = UTC_TIMESTAMP(6),
      o.updated_at = UTC_TIMESTAMP(6);
ALTER TABLE orders
  MODIFY order_status enum('CANCELLED','CONFIRMED','DELIVERED','OUT_FOR_DELIVERY','PACKED',
    'PAYMENT_FAILED','PAYMENT_SUCCESS','PENDING_PAYMENT','REFUNDED') NOT NULL,
  MODIFY subtotal decimal(10,2) NOT NULL,
  MODIFY recipient_name varchar(100) NOT NULL,
  MODIFY created_at datetime(6) NOT NULL,
  MODIFY updated_at datetime(6) NOT NULL;

-- order_items: snapshot the product name and vendor at the time of sale --------------------------
ALTER TABLE order_items
  ADD COLUMN product_name varchar(255) NULL,
  ADD COLUMN vendor_id bigint NULL,
  ADD COLUMN created_at datetime(6) NULL,
  ADD COLUMN updated_at datetime(6) NULL,
  ADD COLUMN version bigint NOT NULL DEFAULT 0,
  ADD COLUMN created_by varchar(100) NULL,
  ADD COLUMN updated_by varchar(100) NULL;
UPDATE order_items oi
  JOIN products p ON p.id = oi.product_id
  JOIN orders o ON o.id = oi.order_id
  SET oi.product_name = p.name,
      oi.vendor_id = p.vendor_id,
      oi.created_at = o.created_at,
      oi.updated_at = o.created_at;
ALTER TABLE order_items
  MODIFY product_name varchar(255) NOT NULL,
  MODIFY created_at datetime(6) NOT NULL,
  MODIFY updated_at datetime(6) NOT NULL;

-- payments ---------------------------------------------------------------------------------------
ALTER TABLE payments
  MODIFY payment_method varchar(30) NULL,
  MODIFY payment_status enum('CANCELLED','CREATED','FAILED','PENDING','REFUNDED','REFUND_PENDING',
    'SUCCESS') NOT NULL,
  DROP INDEX UKrol00hkuib85qfvvujdxkw816,
  ADD COLUMN currency varchar(3) NOT NULL DEFAULT 'INR',
  ADD COLUMN failure_reason varchar(255) NULL,
  ADD COLUMN refund_id varchar(64) NULL,
  ADD COLUMN version bigint NOT NULL DEFAULT 0,
  ADD COLUMN created_by varchar(100) NULL,
  ADD COLUMN updated_by varchar(100) NULL;
UPDATE payments
  SET payment_status = CASE payment_status
        WHEN 'PENDING' THEN 'CREATED' WHEN 'CANCELLED' THEN 'FAILED' ELSE payment_status END,
      razorpay_order_id = COALESCE(razorpay_order_id, CONCAT('legacy_', id)),
      created_at = COALESCE(created_at, UTC_TIMESTAMP(6)),
      updated_at = COALESCE(updated_at, created_at, UTC_TIMESTAMP(6));
ALTER TABLE payments
  MODIFY payment_status enum('CREATED','FAILED','REFUNDED','REFUND_PENDING','SUCCESS') NOT NULL,
  MODIFY razorpay_order_id varchar(255) NOT NULL,
  MODIFY created_at datetime(6) NOT NULL,
  MODIFY updated_at datetime(6) NOT NULL;

-- delivery: the old table stored a free-text partner name; deliveries now reference partner
-- accounts (V3). The old rows are kept, read-only, under a new name.
RENAME TABLE delivery TO legacy_delivery;

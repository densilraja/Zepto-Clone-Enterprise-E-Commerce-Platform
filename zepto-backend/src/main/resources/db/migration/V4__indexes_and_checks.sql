-- V4: indexes for the queries the application runs, and CHECK constraints that back up the
-- validation in the code. MySQL enforces CHECK constraints from 8.0.16.

CREATE INDEX idx_orders_user_created ON orders (user_id, created_at);
CREATE INDEX idx_orders_status_due ON orders (order_status, payment_due_at);
CREATE INDEX idx_orders_created ON orders (created_at);
CREATE INDEX idx_order_items_vendor ON order_items (vendor_id);
CREATE INDEX idx_products_category_active ON products (category_id, active, deleted_at);
CREATE INDEX idx_products_name ON products (name);
CREATE INDEX idx_inventory_status ON inventory (status);
CREATE INDEX idx_refresh_tokens_family ON refresh_tokens (family_id);
CREATE INDEX idx_refresh_tokens_expires ON refresh_tokens (expires_at);
CREATE INDEX idx_coupon_redemptions_coupon_user ON coupon_redemptions (coupon_id, user_id);
CREATE INDEX idx_deliveries_partner_assigned ON deliveries (partner_id, assigned_at);
CREATE INDEX idx_delivery_tracking_delivery_time ON delivery_tracking (delivery_id, recorded_at);
CREATE INDEX idx_vendors_status ON vendors (status, deleted_at);

-- Existing rows that would break a constraint are repaired first: a sale price that is not below
-- the list price is removed, and reservations above the stock are capped at the stock.
UPDATE products SET discount_price = NULL
 WHERE discount_price IS NOT NULL AND (discount_price <= 0 OR discount_price >= price);
UPDATE inventory SET reserved_quantity = total_quantity WHERE reserved_quantity > total_quantity;

ALTER TABLE products
  ADD CONSTRAINT ck_products_price CHECK (price > 0),
  ADD CONSTRAINT ck_products_discount CHECK (discount_price IS NULL OR (discount_price > 0 AND discount_price < price));

ALTER TABLE inventory
  ADD CONSTRAINT ck_inventory_quantities CHECK (total_quantity >= 0 AND reserved_quantity >= 0 AND reserved_quantity <= total_quantity),
  ADD CONSTRAINT ck_inventory_threshold CHECK (low_stock_threshold >= 0);

ALTER TABLE cart_items
  ADD CONSTRAINT ck_cart_items_quantity CHECK (quantity > 0);

ALTER TABLE order_items
  ADD CONSTRAINT ck_order_items_amounts CHECK (quantity > 0 AND price >= 0 AND total_price >= 0);

ALTER TABLE orders
  ADD CONSTRAINT ck_orders_amounts CHECK (subtotal >= 0 AND discount_amount >= 0 AND total_amount >= 0);

ALTER TABLE coupons
  ADD CONSTRAINT ck_coupons_values CHECK (discount_value > 0 AND minimum_order_amount >= 0 AND (maximum_discount IS NULL OR maximum_discount > 0)),
  ADD CONSTRAINT ck_coupons_limits CHECK (per_user_limit > 0 AND times_used >= 0 AND (total_usage_limit IS NULL OR total_usage_limit > 0));

ALTER TABLE payments
  ADD CONSTRAINT ck_payments_amount CHECK (amount > 0);

ALTER TABLE users
  ADD CONSTRAINT ck_users_failed_attempts CHECK (failed_login_attempts >= 0);

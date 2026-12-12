-- V3: tables for features added with this version: refresh tokens, idempotency keys, product
-- images, coupon redemptions, payment webhooks and delivery partners with tracking.

CREATE TABLE refresh_tokens (
  id bigint NOT NULL AUTO_INCREMENT,
  user_id bigint NOT NULL,
  token_hash varchar(64) NOT NULL,
  family_id varchar(36) NOT NULL,
  expires_at datetime(6) NOT NULL,
  revoked_at datetime(6) NULL,
  created_at datetime(6) NOT NULL,
  updated_at datetime(6) NOT NULL,
  created_by varchar(100) NULL,
  updated_by varchar(100) NULL,
  version bigint NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  CONSTRAINT uk_refresh_tokens_hash UNIQUE (token_hash),
  CONSTRAINT fk_refresh_tokens_user FOREIGN KEY (user_id) REFERENCES users (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE idempotency_records (
  id bigint NOT NULL AUTO_INCREMENT,
  user_id bigint NOT NULL,
  operation varchar(50) NOT NULL,
  idempotency_key varchar(100) NOT NULL,
  resource_id bigint NOT NULL,
  created_at datetime(6) NOT NULL,
  updated_at datetime(6) NOT NULL,
  created_by varchar(100) NULL,
  updated_by varchar(100) NULL,
  version bigint NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  CONSTRAINT uk_idempotency_user_operation_key UNIQUE (user_id, operation, idempotency_key),
  CONSTRAINT fk_idempotency_user FOREIGN KEY (user_id) REFERENCES users (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE product_images (
  id bigint NOT NULL AUTO_INCREMENT,
  product_id bigint NOT NULL,
  storage_key varchar(200) NOT NULL,
  url varchar(500) NOT NULL,
  content_type varchar(50) NOT NULL,
  size_bytes bigint NOT NULL,
  sort_order int NOT NULL,
  created_at datetime(6) NOT NULL,
  updated_at datetime(6) NOT NULL,
  created_by varchar(100) NULL,
  updated_by varchar(100) NULL,
  version bigint NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  CONSTRAINT uk_product_images_storage_key UNIQUE (storage_key),
  CONSTRAINT fk_product_images_product FOREIGN KEY (product_id) REFERENCES products (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Carry over the single image URL of existing products as their first image. The key is marked
-- legacy/ so deleting such an image removes only the row (there is no stored file).
INSERT INTO product_images
  (product_id, storage_key, url, content_type, size_bytes, sort_order, created_at, updated_at)
SELECT id, CONCAT('legacy/', id), LEFT(image_url, 500), 'image/unknown', 0, 0, created_at, updated_at
  FROM products
 WHERE image_url IS NOT NULL AND image_url <> '';

CREATE TABLE coupon_redemptions (
  id bigint NOT NULL AUTO_INCREMENT,
  coupon_id bigint NOT NULL,
  user_id bigint NOT NULL,
  order_id bigint NOT NULL,
  discount_amount decimal(10,2) NOT NULL,
  created_at datetime(6) NOT NULL,
  updated_at datetime(6) NOT NULL,
  created_by varchar(100) NULL,
  updated_by varchar(100) NULL,
  version bigint NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  CONSTRAINT uk_coupon_redemptions_order UNIQUE (order_id),
  CONSTRAINT fk_coupon_redemptions_coupon FOREIGN KEY (coupon_id) REFERENCES coupons (id),
  CONSTRAINT fk_coupon_redemptions_user FOREIGN KEY (user_id) REFERENCES users (id),
  CONSTRAINT fk_coupon_redemptions_order FOREIGN KEY (order_id) REFERENCES orders (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE payment_webhook_events (
  id bigint NOT NULL AUTO_INCREMENT,
  event_id varchar(64) NOT NULL,
  event_type varchar(64) NOT NULL,
  payload longtext NOT NULL,
  received_at datetime(6) NOT NULL,
  created_at datetime(6) NOT NULL,
  updated_at datetime(6) NOT NULL,
  created_by varchar(100) NULL,
  updated_by varchar(100) NULL,
  version bigint NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  CONSTRAINT uk_payment_webhook_events_event UNIQUE (event_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE delivery_partners (
  id bigint NOT NULL AUTO_INCREMENT,
  user_id bigint NOT NULL,
  vehicle_number varchar(20) NOT NULL,
  available bit(1) NOT NULL DEFAULT b'1',
  created_at datetime(6) NOT NULL,
  updated_at datetime(6) NOT NULL,
  created_by varchar(100) NULL,
  updated_by varchar(100) NULL,
  version bigint NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  CONSTRAINT uk_delivery_partners_user UNIQUE (user_id),
  CONSTRAINT fk_delivery_partners_user FOREIGN KEY (user_id) REFERENCES users (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE deliveries (
  id bigint NOT NULL AUTO_INCREMENT,
  order_id bigint NOT NULL,
  partner_id bigint NOT NULL,
  status enum('ASSIGNED','CANCELLED','DELIVERED','PICKED_UP') NOT NULL,
  assigned_at datetime(6) NOT NULL,
  picked_up_at datetime(6) NULL,
  delivered_at datetime(6) NULL,
  created_at datetime(6) NOT NULL,
  updated_at datetime(6) NOT NULL,
  created_by varchar(100) NULL,
  updated_by varchar(100) NULL,
  version bigint NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  CONSTRAINT uk_deliveries_order UNIQUE (order_id),
  CONSTRAINT fk_deliveries_order FOREIGN KEY (order_id) REFERENCES orders (id),
  CONSTRAINT fk_deliveries_partner FOREIGN KEY (partner_id) REFERENCES delivery_partners (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE delivery_tracking (
  id bigint NOT NULL AUTO_INCREMENT,
  delivery_id bigint NOT NULL,
  status enum('ASSIGNED','CANCELLED','DELIVERED','PICKED_UP') NOT NULL,
  note varchar(255) NULL,
  recorded_at datetime(6) NOT NULL,
  created_at datetime(6) NOT NULL,
  updated_at datetime(6) NOT NULL,
  created_by varchar(100) NULL,
  updated_by varchar(100) NULL,
  version bigint NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  CONSTRAINT fk_delivery_tracking_delivery FOREIGN KEY (delivery_id) REFERENCES deliveries (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

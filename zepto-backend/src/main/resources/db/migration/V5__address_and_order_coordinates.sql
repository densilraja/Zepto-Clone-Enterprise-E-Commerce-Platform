-- Add optional GPS coordinates to customer addresses and order delivery snapshots.

ALTER TABLE addresses
  ADD COLUMN latitude DECIMAL(10, 7) NULL,
  ADD COLUMN longitude DECIMAL(10, 7) NULL,
  ADD CONSTRAINT chk_addresses_latitude CHECK (latitude IS NULL OR (latitude >= -90 AND latitude <= 90)),
  ADD CONSTRAINT chk_addresses_longitude CHECK (longitude IS NULL OR (longitude >= -180 AND longitude <= 180));

ALTER TABLE orders
  ADD COLUMN delivery_latitude DECIMAL(10, 7) NULL,
  ADD COLUMN delivery_longitude DECIMAL(10, 7) NULL,
  ADD CONSTRAINT chk_orders_delivery_latitude CHECK (delivery_latitude IS NULL OR (delivery_latitude >= -90 AND delivery_latitude <= 90)),
  ADD CONSTRAINT chk_orders_delivery_longitude CHECK (delivery_longitude IS NULL OR (delivery_longitude >= -180 AND delivery_longitude <= 180));

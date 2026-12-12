-- Demo catalogue for local development only (loaded by the dev profile from classpath:db/dev).
-- Contains no accounts: create the admin with ADMIN_BOOTSTRAP_EMAIL / ADMIN_BOOTSTRAP_PASSWORD
-- and customers through the register endpoint. Safe to re-run: rows are matched by name or code.

INSERT INTO categories (name, description, image_url, active, created_at, updated_at, created_by, version)
SELECT * FROM (
  SELECT 'Fruits & Vegetables' AS name, 'Fresh produce delivered daily' AS description,
         'https://images.example.com/categories/fruits.jpg' AS image_url, b'1' AS active,
         UTC_TIMESTAMP(6) AS created_at, UTC_TIMESTAMP(6) AS updated_at, 'seed' AS created_by, 0 AS version
  UNION ALL SELECT 'Dairy & Breakfast', 'Milk, bread, eggs and more',
         'https://images.example.com/categories/dairy.jpg', b'1', UTC_TIMESTAMP(6), UTC_TIMESTAMP(6), 'seed', 0
  UNION ALL SELECT 'Snacks & Munchies', 'Chips, biscuits and namkeen',
         'https://images.example.com/categories/snacks.jpg', b'1', UTC_TIMESTAMP(6), UTC_TIMESTAMP(6), 'seed', 0
  UNION ALL SELECT 'Cold Drinks & Juices', 'Soft drinks, juices and water',
         'https://images.example.com/categories/drinks.jpg', b'1', UTC_TIMESTAMP(6), UTC_TIMESTAMP(6), 'seed', 0
) seed
WHERE NOT EXISTS (SELECT 1 FROM categories c WHERE c.name = seed.name);

INSERT INTO products (name, description, price, discount_price, brand, unit, active, category_id,
                      created_at, updated_at, created_by, version)
SELECT seed.name, seed.description, seed.price, seed.discount_price, seed.brand, seed.unit, b'1', c.id,
       UTC_TIMESTAMP(6), UTC_TIMESTAMP(6), 'seed', 0
FROM (
  SELECT 'Banana Robusta' AS name, 'Naturally ripened bananas' AS description, 60.00 AS price,
         49.00 AS discount_price, 'Fresho' AS brand, '6 pcs' AS unit, 'Fruits & Vegetables' AS category
  UNION ALL SELECT 'Onion', 'Medium-sized red onions', 45.00, NULL, 'Fresho', '1 kg', 'Fruits & Vegetables'
  UNION ALL SELECT 'Tomato Hybrid', 'Firm, juicy tomatoes', 38.00, 32.00, 'Fresho', '500 g', 'Fruits & Vegetables'
  UNION ALL SELECT 'Toned Milk', 'Pasteurised toned milk', 29.00, NULL, 'Amul', '500 ml', 'Dairy & Breakfast'
  UNION ALL SELECT 'Brown Bread', 'Whole wheat sandwich bread', 55.00, 50.00, 'Harvest Gold', '400 g', 'Dairy & Breakfast'
  UNION ALL SELECT 'Farm Eggs', 'Free-range brown eggs', 96.00, 89.00, 'Eggoz', '6 pcs', 'Dairy & Breakfast'
  UNION ALL SELECT 'Classic Salted Chips', 'Crispy potato chips', 20.00, NULL, 'Lay''s', '52 g', 'Snacks & Munchies'
  UNION ALL SELECT 'Aloo Bhujia', 'Spicy gram-flour noodles', 110.00, 99.00, 'Haldiram''s', '400 g', 'Snacks & Munchies'
  UNION ALL SELECT 'Orange Juice', 'No added sugar', 130.00, 115.00, 'Real', '1 L', 'Cold Drinks & Juices'
  UNION ALL SELECT 'Mineral Water', 'Packaged drinking water', 20.00, NULL, 'Bisleri', '1 L', 'Cold Drinks & Juices'
) seed
JOIN categories c ON c.name = seed.category
WHERE NOT EXISTS (SELECT 1 FROM products p WHERE p.name = seed.name AND p.vendor_id IS NULL);

INSERT INTO inventory (product_id, total_quantity, reserved_quantity, low_stock_threshold, warehouse,
                       status, created_at, updated_at, created_by, version)
SELECT p.id, 100, 0, 10, 'MAIN', 'IN_STOCK', UTC_TIMESTAMP(6), UTC_TIMESTAMP(6), 'seed', 0
FROM products p
WHERE p.created_by = 'seed' AND NOT EXISTS (SELECT 1 FROM inventory i WHERE i.product_id = p.id);

INSERT INTO coupons (code, description, discount_type, discount_value, minimum_order_amount,
                     maximum_discount, expires_at, active, per_user_limit, total_usage_limit,
                     times_used, created_at, updated_at, created_by, version)
SELECT * FROM (
  SELECT 'WELCOME50' AS code, 'Rs. 50 off your first order above Rs. 199' AS description,
         'FIXED' AS discount_type, 50.00 AS discount_value, 199.00 AS minimum_order_amount,
         NULL AS maximum_discount, TIMESTAMPADD(YEAR, 1, UTC_TIMESTAMP(6)) AS expires_at,
         b'1' AS active, 1 AS per_user_limit, NULL AS total_usage_limit, 0 AS times_used,
         UTC_TIMESTAMP(6) AS created_at, UTC_TIMESTAMP(6) AS updated_at, 'seed' AS created_by, 0 AS version
  UNION ALL SELECT 'SAVE10', '10% off up to Rs. 100 on orders above Rs. 499', 'PERCENTAGE', 10.00,
         499.00, 100.00, TIMESTAMPADD(YEAR, 1, UTC_TIMESTAMP(6)), b'1', 3, NULL, 0,
         UTC_TIMESTAMP(6), UTC_TIMESTAMP(6), 'seed', 0
) seed
WHERE NOT EXISTS (SELECT 1 FROM coupons c WHERE c.code = seed.code);

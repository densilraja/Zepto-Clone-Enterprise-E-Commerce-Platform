# Database

MySQL 8.4, schema managed only by Flyway (`zepto-backend/src/main/resources/db/migration`).
Hibernate runs with `ddl-auto: validate`, so the app refuses to start if entities and schema drift.

## Migrations

| Version | What |
| --- | --- |
| `V1__baseline_schema.sql` | The schema the original Hibernate `ddl-auto: update` produced. Existing databases are baselined at V1 (`baseline-on-migrate`), so it only runs on empty databases. |
| `V2__upgrade_existing_tables.sql` | Non-destructive upgrade of existing tables: audit columns and optimistic-lock `version`, status renames (`SHIPPED` → `OUT_FOR_DELIVERY`, `PENDING` → `CREATED`, `CANCELLED` payments → `FAILED`), merges duplicate cart lines, keeps the old `delivery` table as `legacy_delivery`. |
| `V3__new_tables.sql` | Refresh tokens, idempotency records, product images (copies old `image_url` values), coupon redemptions, payment webhook events, delivery partners, deliveries and tracking. |
| `V4__indexes_and_checks.sql` | Indexes for every foreign key and hot query, unique keys and `CHECK` constraints (repairs invalid rows first). |
| `db/dev/R__dev_seed_data.sql` | Sample categories, products, stock and coupons; loaded only in the `dev` profile. No accounts. |

Rules: never edit a released migration; add a new `V<n>__description.sql`. Destructive changes
(dropping columns or tables) go in their own migration after the code stops using them.

## Tables

| Table | Holds |
| --- | --- |
| `users` | Accounts for every role, BCrypt hash, lockout counters |
| `refresh_tokens` | SHA-256 hashes of refresh tokens, family id, expiry and revocation |
| `vendors` | Shop details, GSTIN, PAN, approval status and reason |
| `categories` | Catalogue categories (soft delete) |
| `products`, `product_images` | Products (soft delete) and their images by storage key |
| `inventory` | Total and reserved quantity per product, low-stock threshold, warehouse |
| `cart`, `cart_items` | One cart per customer, unique product per cart |
| `addresses` | Customer delivery addresses, one default |
| `coupons`, `coupon_redemptions` | Coupon rules and per-order redemptions for usage limits |
| `orders`, `order_items` | Orders with a snapshot of address, prices and coupon |
| `idempotency_records` | Keys and stored responses for idempotent order placement |
| `payments`, `payment_webhook_events` | Razorpay payments and processed webhook ids |
| `delivery_partners`, `deliveries`, `delivery_tracking` | Riders, assignments and the tracking timeline |
| `legacy_delivery` | The pre-1.0 delivery table, kept read-only for reference |

Every table extending `BaseEntity` has `created_at`, `updated_at`, `created_by`, `updated_by` and
a `version` column for optimistic locking.

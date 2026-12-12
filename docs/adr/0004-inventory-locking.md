# 4. Pessimistic row locks for stock reservation

- Status: Accepted
- Date: 2026-12-12

## Context

Popular products sell out in seconds. Two customers buying the last unit at the same time must not
both succeed. Optimistic locking alone would make one of them fail with a retry error at random.

## Decision

Order placement loads the inventory rows of the cart's products with `SELECT ... FOR UPDATE`
(`@Lock(PESSIMISTIC_WRITE)`), in product-id order to avoid deadlocks, checks
`total - reserved >= quantity`, and increases `reserved`. Payment success turns the reservation
into a sale; cancellation and payment expiry release it. Coupons with usage limits are locked the
same way. Every other entity uses optimistic locking through a `version` column.

## Consequences

Correct under concurrency, verified by `InventoryConcurrencyIT` (12 buyers, 5 units, exactly 5
orders). Locks are held only for the short placement transaction. Very hot single products are
serialised, which is acceptable at this scale.

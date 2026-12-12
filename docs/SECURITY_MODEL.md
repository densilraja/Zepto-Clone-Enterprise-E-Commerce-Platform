# Security model

## Roles

| Role | Can |
| --- | --- |
| Guest | Browse categories and products, register, apply as a vendor |
| `USER` | Cart, addresses, orders, payments, tracking of own orders |
| `VENDOR` | Own products, images, inventory and orders containing own products, own analytics. Blocked with `VENDOR_NOT_APPROVED` until an admin approves |
| `DELIVERY_PARTNER` | Own assigned deliveries |
| `ADMIN` | Everything above for every record, plus users, vendors, categories, coupons, payments, delivery partners and platform analytics |

Authorisation is enforced twice: `@PreAuthorize` on each endpoint, and an ownership check in the
service. A resource owned by someone else returns `404 RESOURCE_NOT_FOUND`, not 403, so ids cannot
be probed.

## Authentication

- **Access token**: HS256 JWT, 15 minutes, with issuer, audience, subject (user id), role and
  email. Sent as `Authorization: Bearer`. The frontend keeps it in memory only.
- **Refresh token**: random 256-bit value in an `HttpOnly`, `Secure`, `SameSite=Strict` cookie
  scoped to `/api/v1/auth`, valid 7 days. Only its SHA-256 hash is stored. Every refresh rotates
  it; presenting an already used token revokes the whole token family (stolen-token detection).
  Logout and password change revoke all of the user's refresh tokens. See ADR 0005.
- **Passwords**: BCrypt (strength 12), 8 to 72 characters with upper and lower case, a digit and a
  symbol. Unknown emails still run a BCrypt comparison so timing does not reveal accounts.
- **Lockout**: 5 failed logins lock the account for 15 minutes (`ACCOUNT_LOCKED`).
- **Admin bootstrap**: no default admin. The first admin is created from
  `ADMIN_BOOTSTRAP_EMAIL` / `ADMIN_BOOTSTRAP_PASSWORD` only when no admin exists.

## Abuse protection

Per-client token buckets (Bucket4j, ADR 0006), answering `429 RATE_LIMITED` with `Retry-After`:

| Endpoint | Limit |
| --- | --- |
| `POST /auth/login` | 5 per minute |
| `POST /auth/register`, `POST /vendors/register` | 3 per minute |
| `POST /auth/refresh` | 20 per minute |
| `POST /orders`, `POST /payments` | 10 per minute |

Order placement accepts an `Idempotency-Key`; a repeat returns the first result, and reusing a key
for a different request fails with `IDEMPOTENCY_KEY_REUSED`.

## Payments

- Amounts are always computed on the server from the order; the client never sends a price.
- Checkout signatures and webhooks are verified with HMAC-SHA256 and compared in constant time.
- Webhooks are de-duplicated by event id, so retries from Razorpay are safe.

## Transport and browser

- Backend headers: HSTS (prod), `X-Content-Type-Options`, `X-Frame-Options: DENY`,
  `Referrer-Policy`, a restrictive CSP for API responses, `Cache-Control: no-store` on API calls.
- nginx adds a CSP for the SPA that allows scripts and frames only from Razorpay Checkout.
- CORS is limited to `CORS_ALLOWED_ORIGINS` (only needed when the SPA is served from another
  origin, such as the Vite dev server without its proxy).

## Data protection

- Secrets come only from the environment; the app fails to start if one is missing or the JWT key
  is shorter than 256 bits. `.env` is git-ignored and `.env.example` holds placeholders only.
- Logs never contain passwords, tokens or signatures; request DTOs with passwords override
  `toString()`.
- Uploads are checked by magic bytes, size and count, and stored under generated keys.

## Supply chain

CodeQL, Dependabot (Maven, npm, Docker, Actions) and OWASP Dependency-Check run in CI. Docker
images run as non-root users.

See [SECURITY.md](../SECURITY.md) for reporting vulnerabilities and for the keys that must be
rotated because they were once committed.

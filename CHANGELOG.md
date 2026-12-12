# Changelog

All notable changes to this project are documented here. The format follows
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and the project uses
[Semantic Versioning](https://semver.org/).

## [Unreleased]

### Breaking changes

- **Auth**: login and register return a 15-minute access token in the body and set a rotating
  refresh token as an HttpOnly cookie (`zepto_refresh`, path `/api/v1/auth`). Clients must call
  `POST /api/v1/auth/refresh` with the cookie instead of reusing long-lived tokens. New
  `POST /api/v1/auth/logout`.
- **Vendor and admin endpoints**: product, inventory, image and order management moved to
  `/api/v1/manage/...` (shared by vendors and admins). Admin-only endpoints live under
  `/api/v1/admin/...`.
- **Errors**: every error is now an RFC 9457 problem document with an `errorCode`
  (see `docs/ERROR_CODES.md`) instead of the old ad-hoc error body.
- **Coupons**: codes must be 3 to 30 upper-case letters, digits, `-` or `_`; the minimum order
  amount and expiry are required.
- **Orders and payments**: order status `SHIPPED` is now `OUT_FOR_DELIVERY`; payment statuses are
  `CREATED`, `SUCCESS`, `FAILED`, `REFUND_PENDING`, `REFUNDED` (old `PENDING` rows become
  `CREATED`, old `CANCELLED` rows become `FAILED`). Cash on delivery is no longer offered; orders
  are paid online through Razorpay.
- **Delivery**: the old `delivery` table is kept as `legacy_delivery`; deliveries now use
  `deliveries` and `delivery_tracking`.
- **Configuration**: all secrets come from environment variables; the hard-coded admin account is
  gone (use `ADMIN_BOOTSTRAP_EMAIL` / `ADMIN_BOOTSTRAP_PASSWORD`).

### Added

- Complete backend: catalogue search, product images (local or S3), inventory reservations,
  cart with coupons, idempotent order placement, unpaid-order expiry, Razorpay payments, verified
  webhooks and refunds, delivery partners and tracking, email notifications, sales analytics,
  vendor approval workflow, admin user management.
- Security: role-based access with ownership checks, refresh-token rotation with reuse detection,
  account lockout, rate limiting, security headers, CORS allow-list.
- Flyway migrations that upgrade existing databases without data loss.
- Structured JSON logs with trace ids, Prometheus metrics, health probes.
- React + TypeScript frontend for customers, vendors, admins and delivery partners.
- Tests: backend unit, web-slice and Testcontainers integration tests; frontend Vitest + MSW and
  Playwright tests with accessibility checks; coverage gates in the build.
- Docker images, docker compose stack with Mailpit and optional Prometheus and Grafana, GitHub
  Actions CI, CodeQL, Dependabot and release workflow.
- Documentation: architecture, security model, API guide, error codes, database, ADRs.

### Security

- Removed committed database password, JWT key and Razorpay keys. They remain in git history and
  must be rotated; see `SECURITY.md`.

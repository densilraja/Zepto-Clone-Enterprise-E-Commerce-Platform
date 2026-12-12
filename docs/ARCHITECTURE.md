# Architecture

## System context

```mermaid
flowchart LR
  shopper([Customer]) & vendor([Vendor]) & admin([Admin]) & rider([Delivery partner]) --> web[Frontend<br/>React SPA on nginx]
  web -- /api/v1 JSON, same origin --> api[Backend<br/>Spring Boot]
  api --> db[(MySQL 8.4)]
  api --> smtp[SMTP / Mailpit]
  api --> files[(Local disk or S3<br/>product images)]
  api <-- orders, refunds, webhooks --> rzp[Razorpay]
  web -- Checkout widget --> rzp
  prom[Prometheus] -- scrape :8081 --> api
```

nginx serves the built SPA and proxies `/api` and `/uploads` to the backend, so the browser talks to
one origin. That keeps the refresh cookie `SameSite=Strict` and removes the need for CORS in
production.

## Backend

Package by feature under `com.zepto`. Each feature owns its `controller`, `dto`, `entity`,
`mapper`, `repository` and `service` (interface + `impl`). Features talk to each other through
service interfaces or Spring application events, never through another feature's repository.

| Package | Responsibility |
| --- | --- |
| `auth` | Register, login, refresh, logout; refresh-token store with rotation and reuse detection |
| `user` | Profile, password change, admin user search and enable/disable |
| `vendor`, `admin` | Vendor applications and the admin approval workflow |
| `category`, `product`, `productimage` | Catalogue, search specifications, image upload to local disk or S3 |
| `inventory` | Stock, reservations with pessimistic locks, low-stock status |
| `cart`, `coupon` | Cart, coupon evaluation and redemption limits |
| `order` | Order placement (idempotent), status machine, unpaid-order expiry job |
| `payment` | Razorpay orders, signature verification, webhooks, refunds |
| `delivery` | Delivery partners, assignment, tracking timeline |
| `notification` | Email (with retry) and SMS ports, sent after commit from domain events |
| `analytics` | Sales summaries, daily revenue, top products for admins and vendors |
| `security` | JWT filter, `@CurrentUser`, rate limiting, security headers, login lockout |
| `common` | Base entity (audit + optimistic version), error codes, problem details, logging, money |
| `config` | Clock, OpenAPI, async, web and other cross-cutting configuration |

Cross-cutting rules:

- Controllers are thin: validation with Bean Validation, then one service call. Authorisation is
  declared with `@PreAuthorize` and checked again on ownership inside services.
- Entities never leave the service layer; MapStruct maps them to Java `record` DTOs.
- Money is `BigDecimal` with scale 2 and `HALF_EVEN`; time is `Instant` from an injected `Clock`.
- Every error is an RFC 9457 problem with a stable `errorCode` ([ERROR_CODES.md](ERROR_CODES.md)).
- Schema changes are Flyway migrations only; Hibernate runs with `ddl-auto: validate`.

### Checkout and payment

```mermaid
sequenceDiagram
  participant B as Browser
  participant A as Backend
  participant R as Razorpay
  B->>A: POST /orders (Idempotency-Key)
  A->>A: lock stock rows, reserve, redeem coupon, status PENDING_PAYMENT
  A-->>B: 201 order
  B->>A: POST /payments {orderId}
  A->>R: create Razorpay order
  A-->>B: payment with razorpayOrderId and key id
  B->>R: Checkout widget, customer pays
  R-->>B: payment id + signature
  B->>A: POST /payments/verify
  A->>A: verify HMAC, mark paid, commit stock
  R-)A: webhook payment.captured (signed, de-duplicated)
```

Unpaid orders expire after 15 minutes (`OrderExpiryJob`), which releases the reserved stock.
Cancelling a paid order publishes an event; `RefundListener` asks Razorpay for a refund and leaves
the payment in `REFUND_PENDING` for an admin retry if that fails.

### Order status machine

```mermaid
stateDiagram-v2
  [*] --> PENDING_PAYMENT
  PENDING_PAYMENT --> PAYMENT_SUCCESS
  PENDING_PAYMENT --> PAYMENT_FAILED
  PENDING_PAYMENT --> CANCELLED
  PAYMENT_SUCCESS --> CONFIRMED
  PAYMENT_SUCCESS --> CANCELLED
  CONFIRMED --> PACKED
  CONFIRMED --> CANCELLED
  PACKED --> OUT_FOR_DELIVERY
  PACKED --> CANCELLED
  OUT_FOR_DELIVERY --> DELIVERED
  CANCELLED --> REFUNDED
```

## Frontend

```
Zepto-Frontend/src
  api/          typed API client (http.ts) and one module per area: auth, shop, manage, admin
  store/        Zustand session store (access token and user, memory only)
  routes/       route table, role guards, route error boundary
  layouts/      app shell with role-based navigation
  components/   shared UI: form fields, modal, product card, analytics, order details
  pages/        auth, shop, manage (vendor + admin), admin, vendor, partner
  lib/          formatting, validation rules, Razorpay loader, query client, session bootstrap
  test/         MSW server, fixtures and render helper
```

- Server state lives in TanStack Query; only the session is global client state.
- On load the app calls `/auth/refresh`; the HttpOnly cookie restores the session without storing
  tokens in `localStorage`. A 401 on any call triggers one shared refresh and a single retry.
- Each area is a lazily loaded chunk. Forms use React Hook Form with Zod rules that mirror the
  backend's validation, and backend field errors are shown on the matching input.

## Observability

- Logs: plain text in dev, ECS JSON in prod, with `traceId` and `userId` in every line; the same
  `traceId` is returned in error responses and the `X-Request-Id` header.
- Metrics: Micrometer with Prometheus on the management port (8081 in prod), including
  `zepto.orders.placed`, `zepto.payments.*` and `zepto.notifications.email.failures`.
- Health: `/actuator/health/liveness` and `/readiness` for container and orchestrator probes.

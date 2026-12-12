# Zepto Clone: Enterprise E-Commerce Platform

[![CI backend](https://github.com/densilraja/Zepto-Clone-Enterprise-E-Commerce-Platform/actions/workflows/ci-backend.yml/badge.svg)](https://github.com/densilraja/Zepto-Clone-Enterprise-E-Commerce-Platform/actions/workflows/ci-backend.yml)
[![CI frontend](https://github.com/densilraja/Zepto-Clone-Enterprise-E-Commerce-Platform/actions/workflows/ci-frontend.yml/badge.svg)](https://github.com/densilraja/Zepto-Clone-Enterprise-E-Commerce-Platform/actions/workflows/ci-frontend.yml)
[![CodeQL](https://github.com/densilraja/Zepto-Clone-Enterprise-E-Commerce-Platform/actions/workflows/codeql.yml/badge.svg)](https://github.com/densilraja/Zepto-Clone-Enterprise-E-Commerce-Platform/actions/workflows/codeql.yml)
[![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE)

A quick-commerce grocery platform in the style of 10-minute delivery apps: customers shop and pay
online, vendors manage their catalogue and stock, admins run the marketplace and delivery partners
deliver orders.

| Layer | Stack |
| --- | --- |
| Backend | Java 21, Spring Boot 3.5, Spring Security (JWT + rotating refresh cookie), JPA/Hibernate, MySQL 8.4, Flyway, MapStruct, Razorpay, Bucket4j, Micrometer |
| Frontend | React 19, TypeScript (strict), Vite, React Router, TanStack Query, Zustand, React Hook Form + Zod |
| Quality | JUnit 5, Mockito, Testcontainers, GreenMail, JaCoCo; Vitest, Testing Library, MSW, Playwright + axe; Spotless, Checkstyle, SpotBugs, PMD, ESLint, Prettier |
| Ops | Docker, docker compose, GitHub Actions, CodeQL, Dependabot, Prometheus, Grafana |

## Features

- **Customers**: browse and search the catalogue, cart with coupons, saved addresses, checkout
  with Razorpay, idempotent order placement, order history, cancellation and live delivery tracking.
- **Vendors**: apply to sell (GSTIN and PAN checked), manage products and images, stock levels with
  low-stock alerts, process orders and see sales analytics.
- **Admins**: approve, reject or suspend vendors; manage categories, coupons and users; assign
  delivery partners; retry refunds; platform analytics.
- **Delivery partners**: see assigned deliveries and mark them picked up and delivered.
- **Platform**: email notifications, unpaid-order expiry with stock release, automatic refunds on
  cancellation, verified Razorpay webhooks, rate limiting, account lockout, structured JSON logs and
  Prometheus metrics.

## Quick start (Docker)

Requirements: Docker with Compose v2.

```bash
cp .env.example .env        # replace every placeholder; generate JWT_SECRET with: openssl rand -base64 48
docker compose up --build
```

| URL | What |
| --- | --- |
| http://localhost:3000 | Shop (frontend, which also proxies the API) |
| http://localhost:8025 | Mailpit, to read the emails the app sends |

Sign in with `ADMIN_BOOTSTRAP_EMAIL` / `ADMIN_BOOTSTRAP_PASSWORD` from your `.env`. The admin is
created on first start only if no admin exists; remove both values afterwards. Add
`--profile monitoring` to also start Prometheus (http://localhost:9090) and Grafana
(http://localhost:3001).

Payments need Razorpay **test-mode** keys from the Razorpay dashboard. Without real keys everything
works except opening the payment window.

## Local development

Requirements: JDK 21, Node 22.12+, Docker (for MySQL and for the integration tests).

```bash
# Database and mail catcher (reads the same .env as above)
docker compose up -d mysql mailpit

# Backend on http://localhost:8080 (Swagger UI at /swagger-ui.html in the dev profile)
cd zepto-backend
export DB_URL='jdbc:mysql://localhost:3306/zepto?serverTimezone=UTC' DB_USERNAME=zepto DB_PASSWORD=...
export JWT_SECRET=$(openssl rand -base64 48) RAZORPAY_KEY_ID=rzp_test_x RAZORPAY_KEY_SECRET=x RAZORPAY_WEBHOOK_SECRET=x
export ADMIN_BOOTSTRAP_EMAIL=admin@example.com ADMIN_BOOTSTRAP_PASSWORD='Change-Me-1!'
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev

# Frontend on http://localhost:5173, proxying /api to the backend
cd Zepto-Frontend
npm ci
npm run dev
```

The `dev` profile loads sample categories, products and coupons (`WELCOME50`, `SAVE10`).

## Tests and quality gates

| Command | Runs |
| --- | --- |
| `./mvnw verify` (in `zepto-backend`) | Formatting, Checkstyle, SpotBugs, PMD, unit, web-slice and Testcontainers integration tests, JaCoCo gates (80% line / 70% branch overall, 90% for services, security and payment), Javadoc doclint |
| `./mvnw -Pquick verify` | Compile and unit tests only, for fast feedback |
| `npm run lint && npm run typecheck` | ESLint (strict type-checked, jsx-a11y) and TypeScript |
| `npm run test:coverage` | Vitest + Testing Library + MSW with 80% coverage thresholds |
| `npm run e2e` | Playwright browser tests with axe accessibility checks |

Current coverage: backend about 96% lines and 80% branches; frontend about 98% lines and 89% branches.

## Repository layout

```
zepto-backend/     Spring Boot API (package by feature under com.zepto)
Zepto-Frontend/    React + TypeScript single-page app
docs/              Architecture, security model, API, error codes, database, ADRs
ops/               Prometheus and Grafana configuration
.github/           CI workflows, Dependabot, templates
```

## Documentation

- [Architecture](docs/ARCHITECTURE.md)
- [Security model](docs/SECURITY_MODEL.md)
- [API guide](docs/API.md) and [error codes](docs/ERROR_CODES.md)
- [Database and migrations](docs/DATABASE.md)
- [Architecture decision records](docs/adr/)
- [Contributing](CONTRIBUTING.md), [Changelog](CHANGELOG.md), [Security policy](SECURITY.md)

## License

[MIT](LICENSE)

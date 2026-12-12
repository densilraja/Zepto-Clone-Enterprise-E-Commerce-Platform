# 8. Test strategy and coverage gates

- Status: Accepted
- Date: 2026-12-12

## Context

The prototype had no meaningful tests. Payments, stock and security need strong protection
against regressions.

## Decision

- Backend: unit tests with Mockito for services and helpers; `@WebMvcTest` slices for every
  controller including security rules; integration tests on real MySQL with Testcontainers and
  GreenMail for flows (checkout, webhooks, refresh rotation, role matrix, rate limits,
  concurrency). JaCoCo gates: 80% lines and 70% branches overall, 90% for service implementations,
  security and payment classes.
- Frontend: Vitest with Testing Library and MSW against the real route tree, 80% coverage
  thresholds; Playwright for browser flows with axe accessibility checks.
- A failing test is fixed, never skipped or deleted to get green.

## Consequences

The suite caught real defects during the rebuild (for example a coupon rejection that rolled back
the cart transaction). The integration tests need Docker, which CI provides.

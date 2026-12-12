# 6. In-process rate limiting with Bucket4j

- Status: Accepted
- Date: 2026-12-12

## Context

Login, registration, order and payment endpoints attract brute force and abuse. The deployment is
a single backend instance today.

## Decision

A servlet filter applies token-bucket limits per client IP and endpoint, configured in
`app.rate-limit.rules`, using Bucket4j with an in-memory, size-bounded map. Rejected calls get
`429 RATE_LIMITED` with `Retry-After`. Login also has per-account lockout after 5 failures.

## Consequences

No extra infrastructure. With more than one instance the limits apply per instance; at that point
switch Bucket4j to a shared backend such as Redis (supported by the same API) or move limits to
the gateway. Behind a proxy, `server.forward-headers-strategy` must be set so client IPs are real.

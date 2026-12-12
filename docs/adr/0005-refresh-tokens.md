# 5. Short access tokens and rotating refresh tokens in an HttpOnly cookie

- Status: Accepted
- Date: 2026-12-12

## Context

The prototype issued long-lived JWTs stored by the browser, which cannot be revoked and are
exposed to any XSS.

## Decision

- Access token: HS256 JWT valid 15 minutes, kept in memory by the SPA only.
- Refresh token: random 256-bit value in an `HttpOnly`, `Secure`, `SameSite=Strict` cookie limited
  to `/api/v1/auth`, valid 7 days, stored only as a SHA-256 hash.
- Every refresh rotates the token within a family. Reusing a rotated token revokes the family.
- Logout, password change and admin disable revoke all of the user's tokens.
- The SPA is served from the same origin as the API (nginx proxy) so the strict cookie is sent.

## Consequences

Stolen access tokens expire quickly; stolen refresh tokens are detected on reuse. Reloading the
page costs one refresh call. The frontend deduplicates concurrent refreshes because rotation makes
a second parallel refresh look like reuse.

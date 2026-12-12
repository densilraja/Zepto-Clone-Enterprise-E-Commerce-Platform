# 7. ULID-based order numbers

- Status: Accepted
- Date: 2026-12-12

## Context

Sequential order ids reveal sales volume and are guessable. Customers and support still need a
short, readable reference that sorts by time.

## Decision

Orders keep a numeric primary key internally and get a public `orderNumber` of the form
`ZPT-yyyyMMdd-<monotonic ULID>`, generated from the injected `Clock`, unique in the database.
Access is always checked against the owner, whatever identifier is used.

## Consequences

Order numbers are unique across instances without coordination, sortable by creation time and
reveal nothing about volume.

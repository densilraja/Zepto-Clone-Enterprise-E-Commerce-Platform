# 3. Package by feature

- Status: Accepted
- Date: 2026-12-12

## Context

The prototype grouped code by layer (`controller`, `service`, `repository`), which spread each
feature across the tree and let any class reach any repository.

## Decision

Group backend code by feature under `com.zepto` (`order`, `payment`, `inventory`, ...). Each
feature has its own `controller`, `dto`, `entity`, `mapper`, `repository` and `service`. Other
features use its service interface or listen to its events, never its repository. Shared code
lives in `common`, `security` and `config`.

## Consequences

A feature can be understood, tested and changed in one place. Cross-feature calls are explicit,
which keeps a later split into modules or services possible.

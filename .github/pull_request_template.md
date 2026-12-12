## What and why

<!-- What does this change and why is it needed? Link the issue. -->

## How it was tested

- [ ] `./mvnw verify` passes in `zepto-backend` (if backend changed)
- [ ] `npm run lint && npm run typecheck && npm run test:coverage` pass in `Zepto-Frontend` (if frontend changed)
- [ ] New behaviour has tests; no test was skipped or deleted to get green

## Checklist

- [ ] Javadoc on new classes and methods; OpenAPI annotations on new endpoints
- [ ] Database changes are a new Flyway migration (existing migrations unchanged)
- [ ] New error cases use an `ErrorCode` and are listed in `docs/ERROR_CODES.md`
- [ ] Breaking API changes are noted in `CHANGELOG.md`
- [ ] No secrets, keys or personal data in the diff

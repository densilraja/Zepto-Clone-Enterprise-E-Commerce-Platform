# Contributing

Thanks for helping. This guide covers the workflow and the checks a change must pass.

## Workflow

1. Open an issue first for anything bigger than a small fix.
2. Branch from `main`: `feat/<topic>`, `fix/<topic>`, `docs/<topic>`.
3. Commit with [Conventional Commits](https://www.conventionalcommits.org/):
   `feat(order): ...`, `fix(payment): ...`, `test(cart): ...`, `docs: ...`. Mark breaking changes
   with `!` or a `BREAKING CHANGE:` footer and add them to `CHANGELOG.md`.
4. Open a pull request using the template. CI must be green and a code owner must approve.

## Before you push

```bash
# Backend
cd zepto-backend
./mvnw spotless:apply     # format
./mvnw verify             # everything CI runs (needs Docker for Testcontainers)

# Frontend
cd Zepto-Frontend
npm run format && npm run lint && npm run typecheck
npm run test:coverage
npm run e2e               # optional locally, runs in CI
```

The Husky pre-commit hook runs ESLint and Prettier on staged frontend files.

## Rules

- **Tests**: new behaviour needs tests. Never skip, disable or delete a failing test to get green;
  fix the code or the test. Coverage gates are in `pom.xml` and `vite.config.ts`.
- **Javadoc**: every Java class and method, including private ones, and a `package-info.java` in
  every package. Endpoints carry OpenAPI annotations.
- **Database**: only new Flyway migrations; never edit one that has been released.
- **Errors**: throw a `BusinessException` subclass with an `ErrorCode`; add new codes to
  `docs/ERROR_CODES.md`.
- **Security**: no secrets, keys or personal data in code, tests, logs or fixtures. Configuration
  comes from environment variables with placeholders in `.env.example`.
- **Architecture**: keep package-by-feature (ADR 0003) and the `/api/v1` prefix. Significant
  decisions get an ADR in `docs/adr`.

## Releasing

Update `CHANGELOG.md`, bump versions in `pom.xml` and `package.json`, then push a tag `vX.Y.Z`.
The release workflow builds and publishes both Docker images and creates the GitHub release.

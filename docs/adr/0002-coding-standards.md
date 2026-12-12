# 2. Google Java Style, enforced by the build

- Status: Accepted
- Date: 2026-12-12

## Context

Formatting debates and inconsistent style slow reviews. Manual checks are forgotten.

## Decision

- Java follows Google Java Style, applied by Spotless with google-java-format and checked by
  Checkstyle (`config/checkstyle`). SpotBugs with FindSecBugs and a curated PMD ruleset catch bug
  patterns. All run in `./mvnw verify` and fail the build.
- Every class and method, private ones included, has Javadoc; every package has `package-info`.
  Javadoc doclint fails the build on warnings.
- DTOs are records, mapping uses MapStruct, injection is by constructor, configuration uses typed
  `@ConfigurationProperties`, money is `BigDecimal` with `HALF_EVEN`, time is `Instant` from a
  `Clock`.
- TypeScript uses `strict`, ESLint strict type-checked rules with jsx-a11y, and Prettier, checked
  in CI and on commit through Husky and lint-staged.

## Consequences

`./mvnw spotless:apply` and `npm run format` fix formatting automatically. Suppressions need a
reason in a comment and are reviewed.

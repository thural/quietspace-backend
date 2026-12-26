# ADR 006: Spring Boot 4.2.1 Baseline and Modular Starter Migration

## Status
Accepted

## Context
The application was on Spring Boot 4.1.0. Spring Boot 4.2.1 is the current stable patch (released December 17, 2026), while 4.0.x reaches EOL on December 31, 2026, 4.1.x is supported through July 31, 2027, and 4.2.x is supported through December 31, 2027.

Spring Boot 4 also modularizes starters, moves test slices to new packages, and adopts Jackson 3 (`tools.jackson.*`) for JSON databind. The upgrade therefore required auditing all Gradle modules for deprecated starters, Jackson 2 leftovers, and deprecated test annotations rather than only changing the Boot version number.

## Decision
Adopt the following baseline across all modules:

- **Framework:** Spring Boot `4.2.1` with Spring Dependency Management `1.1.7`, built with Gradle wrapper `9.8.0` and embedded Kotlin `2.4.10`.
- **Modular starters:** replace the deprecated `spring-boot-starter-web` with `spring-boot-starter-webmvc`; use `spring-boot-starter-flyway` for migrations; use `spring-boot-starter-webmvc-test` and `spring-boot-starter-data-jpa-test` alongside `spring-boot-starter-test` for tests.
- **Test infrastructure:** migrate to Testcontainers `2.0.5` and Boot 4 test package names (`org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest`, `org.springframework.boot.test.web.server.LocalServerPort`). Do not use deprecated `@MockBean`/`@SpyBean`.
- **Jackson:** application code uses Jackson 3 (`tools.jackson.databind.*`, `tools.jackson.core.*`), with `com.fasterxml.jackson.annotation.*` retained for shared annotations. The RabbitMQ message converter uses `JacksonJsonMessageConverter`.
  - Jackson 2 `com.fasterxml.jackson.core:jackson-databind:2.21.9` remains transitively via Springwolf `3.0.0` and `jjwt-jackson:0.13.0`, managed by the Spring Boot BOM. It is not imported directly by application databind code and is retained deliberately until those dependencies support Jackson 3.
- **REST conventions:** domain REST controllers are exposed under `/api/v1/...` (including `/api/v1/auth`). Infrastructure/diagnostic endpoints (`/health`, `/hello`, `/ws`, `/ws/raw`) remain unversioned.
- **JDK `javax.*` usage:** only JDK packages (`javax.crypto.SecretKey`, `javax.imageio.ImageIO`) remain; no Jakarta EE `javax.*` imports remain.

## Consequences
### Positive
- Stays on the latest stable Boot 4.2 patch with the longest support window.
- Uses Boot 4's modular starter layout and current test-slice packages.
- Application JSON code follows the Jackson 3 API while preserving compatibility with shared Jackson annotations.
- All modules resolve Spring Boot artifacts to `4.2.1`, and the full test suite passes.

### Negative
- Jackson 2 and Jackson 3 coexist on the runtime classpath because Springwolf and JJWT still depend on Jackson 2; dependency upgrades must keep watching for a Jackson 3 migration path.
- Boot 4 package and starter changes require keeping docs, tests, and module conventions synchronized with the new module names.

### Neutral
- `spring-boot-starter-test` remains the aggregate test starter, while web/JPA slice test annotations come from their Boot 4 modular test starters.
- Transitive Jackson 2 is an ecosystem compatibility constraint, not a duplicate-version conflict: Boot dependency management resolves it to `2.21.9`.

## Alternatives Considered
- **Stay on Spring Boot 4.1.x:** avoids immediate migration work but shortens the support window and accumulates upgrade debt.
- **Partial starter audit:** leaving the deprecated web starter or old test packages would hide Boot 4 incompatibilities and risk future build/test breakage.
- **Force-exclude Jackson 2 globally:** breaks Springwolf and JJWT at runtime because they still bind to `com.fasterxml.jackson.databind`, risking startup and messaging failures.
- **Renumber existing ADR 001 for this baseline:** unnecessary churn and broken references across ADRs and rules; this ADR takes the next available number instead.

## Related ADRs
- ADR 001: Core/Domain Split Architecture
- ADR 002: Virtual Threads for Concurrency
- ADR 003: Transactional Outbox Pattern for Domain Events

## References
- Spring Boot 4.2.1 release notes and Spring Boot 4 modular starter documentation
- Spring Framework 7 / Jackson 3 migration guidance
- Testcontainers 2.0 migration documentation
- Architecture / module documentation updated for Spring Boot 4.2.1 (`docs/architecture/system-architecture-overview.md`, `docs/build/gradle-modular-build-system.md`)

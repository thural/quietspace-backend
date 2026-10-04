# core-data — Reserved Persistence Infrastructure (Currently Empty)

**Gradle:** `:core:core-data` · **Package root:** `dev.thural.quietspace.core.data` (reserved, no production types yet)
**Dependencies:** `implementation(project(":core:core-shared"))`,
`spring-boot-starter-data-jpa`, `spring-boot-starter-security`, `mapstruct`;
`annotationProcessor`: `mapstruct-processor`, `lombok-mapstruct-binding`.
**ArchUnit:** `CoreDataArchitectureRulesTest` — must NOT depend on `core.web`,
`core.security`, `core.messaging` (`allowEmptyShould=true`, passes vacuously).

## 1. Responsibilities / Features

Placeholder / reserved module for future shared data-access concerns. Intended
home for:

- Shared base repositories, auditing config (`@EnableJpaAuditing`),
  JPA converters, MapStruct mappers, HikariCP tuning.

Today it ships **no production sources** (`src/main/java` is empty; only the
ArchUnit test exists). All JPA entities/repositories currently live in
`core-shared` (`BaseEntity`, `OutboxEvent*`) and the domain modules.
Its only active function is architectural: it encodes the boundary that the
data layer stays independent of web/security/messaging.

## 2. External API — consumed by other modules / app

None. No exported types; the built artifact is effectively empty.
Domain modules declare `implementation(project(":core:core-data"))` today so the
future shared persistence API can be adopted without build-file churn.

## 3. Internal / Encapsulated logic

None. The single test class `CoreDataArchitectureRulesTest` is build-time
policy, not runtime logic.

## 4. Consumers

Referenced by domain modules (`domain-user`, `domain-post`, `domain-photo`,
`domain-comment`, `domain-reaction`, `domain-message`, `domain-notification`)
as a forward-compatibility dependency; no code imports from it yet.

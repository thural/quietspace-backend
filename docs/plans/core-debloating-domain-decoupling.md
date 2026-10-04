# Plan: Core De-bloating + Domain-Agnostic Decoupling

## Decisions (locked)

1. **Keep `core-shared` name (slimmed)** + extract **`core-eventing`** — no mass rename; minimizes import/Gradle churn while achieving the SRP goal.
2. **New `infra-mail`** module — `domain-notification` stays a pure sink (aggregation, preferences, realtime WS push); SMTP/Resend/Thymeleaf side-effects live in the `infra-` tier.
3. **Option B via `UserDeletedEvent`** — break the `user → photo` synchronous edge with a domain event; then move `UserProfilePort` to `domain-user.api` so `photo → user` is strictly one-way.
4. **Generic `String`/URN `contentType`** (and generic reaction kind) — `domain-reaction` becomes a reusable engagement engine; new content types (`domain-article`, `domain-video`) require zero reaction changes.

## Target end state

```text
core-shared (slimmed: BaseResponse, exceptions, Role/Permission/StatusType,
  PagingProvider/PageUtils; no JPA/AMQP/mail/thumbnailator/JJWT)
core-data (hydrated: BaseEntity, OffsetDateTimeProvider/auditing config)
  ↑                    ↑
core-eventing          core-security (sole JWT owner: port/JwtTokenService + JwtService)
  ↑ (DomainEvent, EventSerializer, TransactionalEventPublisher,
     OutboxEvent(+Repo), ProcessedEvent(+Repo), EmailEvent + all domain events incl. new UserDeletedEvent)
  ↑
infra-mail ──→ consumes EmailEvent only (EmailService, Smtp/Resend impls,
  EmailEventPublisher/Consumer, Thymeleaf templates, mail/amqp starters)
  ↑
domain-notification (pure sink: NotificationEventListener → WS push + EmailEvent publish; zero mail starters)
domain-user ──events──→ domain-photo (UserDeletedEvent → deletePhotoByEntityId; no sync call)
domain-photo → domain-user.api (UserProfileCommandPort — one-way only)
domain-reaction (String contentType/contentUrn + String reactionKind; zero EntityType/ReactionType imports)
```

`settings.gradle.kts` delta is only **+2 lines**: `include("core:core-eventing")`, `include("infra:infra-mail")`.

---

## Phase 1 — Consolidate JWT into `core-security` (do first)

**Why:** verified duplicate: `core-shared/security/JwtTokenService.java` ≡ `core-security/port/JwtTokenService.java` (identical 8 methods). All production code (`JwtFilter`, `JwtService`, `core-messaging/config/WebSocketConfig`, `domain-user/auth/AuthService`, all slice tests) already imports the `core-security` type. Only `core-shared/.../JwtTokenServiceImplTest.java` uses the old one.

- Delete `core-shared/.../security/JwtTokenService.java`, `JwtTokenServiceImpl.java` (JJWT HS256 impl), and `AuthenticationProvider.java` if duplicated by `core-security/port/AuthenticationProvider.java`.
- Delete `core-shared/.../security/JwtTokenServiceImplTest.java`; fold issuer/audience/expiry/`jti` cases into `core-security` `JwtService` tests.
- `core-shared/build.gradle.kts`: remove `jjwt-api/impl/jackson`; audit remaining need for `spring-boot-starter-security` (likely removable after Phases 2–3).
- Verify: grep zero `core.shared.security` imports; `./gradlew :core:core-shared:test :core:core-security:test`.
- Risk: near-zero. Rollback = revert 3 deletes.

## Phase 2 — `core-data` hydration + `core-eventing` extraction + base ArchUnit (fused)

**Why fused:** `OutboxEvent`/`ProcessedEvent` extend `BaseEntity`. Moving `BaseEntity` later (old Phase 6) would force re-opening `core-eventing` to rewrite entity imports and Gradle deps — classic cascading rework. Hydrating `core-data` first lets outbox entities extend `dev.thural.quietspace.core.data.BaseEntity` from day one. Foundational ArchUnit lands here too, so PR3–PR5 move files under active guardrails instead of deferring enforcement to the end.

- Move (git-mv) `entity/BaseEntity.java`, `util/OffsetDateTimeProvider.java` (+ JPA auditing config) from `core-shared` → `core-data` (`dev.thural.quietspace.core.data.*`). No table renames; MySQL `validate` startup check. Domains needing DB keep `implementation(core-data)`; others drop JPA.
- New `core/core-eventing/build.gradle.kts`: `implementation(project(":core:core-shared"))`, `implementation(project(":core:core-data"))`, `spring-boot-starter-data-jpa`, `spring-boot-starter-amqp`, `jackson-databind + jsr310`. `core-shared` drops `amqp` and `data-jpa` in the same PR, keeping only `web/security/validation` as needed.
- Move (git-mv) from `core-shared/.../event/` → `core-eventing (dev.thural.quietspace.core.eventing)`:
  `DomainEvent`, `EventSerializer`, `TransactionalEventPublisher`, `OutboxEvent(+Repository)`, `ProcessedEvent(+Repository)`, `UserRegistered/Followed/Unfollowed/PrivacyChanged`, `PostCreated`, `CommentCreated`, `MessageSent`, `ReactionAddedEvent` (+ new `UserDeletedEvent` in Phase 4). Outbox entities import `core.data.BaseEntity` directly — never the old path.
  - `EmailEvent` deliberately stays in `core-shared` in this phase: the mail publisher/consumer still live there, and moving the event now would create a `shared ↔ eventing` module cycle (Gradle forbids cycles). `EmailEvent` moves to `infra-mail` together with the mail code in Phase 3.
- Update imports in: `domain-user` (`AuthService`, `UserServiceImpl`), `domain-post` (+ `PostVisibilityProjector`), `domain-comment`, `domain-message`, `domain-reaction`, `domain-notification/NotificationEventListener`.
- Move `EventSerializerTest` and outbox repository tests with their subjects.
- Base ArchUnit (active from this PR): new `CoreEventingArchitectureRulesTest` (no deps on `core-security/messaging/web`, no domain); tighten `CoreSharedArchitectureRulesTest` to forbid `core-eventing`/`core-data` (slimmed core stays bottom); add `CoreDataArchitectureRulesTest` coverage for the newly hydrated types. Full `api/`-isolation suite is still expanded in Phase 6 — but from here on, new modules/ports land under CI protection.
- Verify: `./gradlew check`; outbox round-trip IT still green; confirm no domain module imports `core.shared.event` or `core.shared.entity` anymore.

## Phase 3 — Create `infra-mail` (keep notification pure)

- New `infra/infra-mail/build.gradle.kts`: `implementation(core-shared, core-eventing)`, `spring-boot-starter-mail`, `spring-boot-starter-amqp`, `thymeleaf-spring6`, HTTP client for Resend. Remove all three from `core-shared`.
- Move: `service/EmailService`, `service/impl/{SmtpEmailService,ResendEmailService,EmailEventPublisher,EmailEventConsumer}`, `event/EmailEvent` (+ `EmailEventTest`), `service/SecurityAuditService` (or to `core-security` if audit is preferred with auth — default stays `infra-mail` to keep diff small), `templates/activate_account.*`, `EmailServiceTest/IT`, `EmailEventConsumer/PublisherTest`.
- `NotificationEventListener` keeps its `EmailEventPublisher` dependency but now from `infra-mail`; `domain-notification/build.gradle.kts` gains `implementation(project(":infra:infra-mail"))` — still no mail starters of its own.
- App wiring: component-scan must cover `dev.thural.quietspace.infra.mail` (verify `@Profile(dev,testcontainers)` SMTP vs `(staging,prod)` Resend still activates; `emailExecutor` async config moves with it).
- Verify: mail ITs in `infra-mail`; notification listener test mocks publisher interface (unchanged behavior).

## Phase 4 — Break `user → photo` sync; move `UserProfilePort` (Option B)

Current verified cycle risk: `UserServiceImpl.deleteUserById()` calls `photoService.deletePhotoByEntityId(userId)` synchronously **and** `UserMapper` injects `PhotoService.getPhotoById()` for reads; `PhotoServiceImpl` calls back via `UserProfilePort.currentUserId()/setProfilePhoto()`.

1. **Add `UserDeletedEvent`** in `core-eventing` (`aggregateType=User`, `aggregateId=userId`, `eventType=UserDeleted`, payload `userId + deletedAt`), following the `DomainEvent` pattern (default ctor sets `eventType`, full ctor sets aggregate).
2. **`domain-user` publishes, stops calling photo (write AND read edges severed in the same step):**
   - `UserServiceImpl.deleteUserById()`: `userRepository.deleteById()` + `transactionalEventPublisher.publish(new UserDeletedEvent(...))`; **delete** the `photoService.deletePhotoByEntityId()` call and the `PhotoService` field.
   - `UserMapper`: switch from concrete `PhotoService.getPhotoById()` to `PhotoQueryPort` (`domain-photo.api`, e.g. `getPhotoSummary`). Leaving the `UserMapper → PhotoService` import would immediately violate the `api/`-isolation ArchUnit rule once enabled — fixing both edges here avoids touching `domain-user` twice.
   - Add `EventSerializerTest` round-trip + service test asserting the event is published in the same TX.
3. **`domain-photo` consumes independently:**
   - New `PhotoCleanupListener` (`@EventListener UserDeletedEvent`, idempotency via `ProcessedEvent.existsByEventId` pattern copied from `NotificationEventListener`): calls existing `deletePhotoByEntityId(entityId)`.
   - Acceptable eventual-consistency window: user row deleted before photo bytes; document orphan-sweep job as follow-up (reuse `TokenCleanupScheduler` pattern if needed).
4. **Move the port (implemented as `domain-photo.api.PhotoUserPort`, NOT `domain-user.api` — deliberate deviation):** placing the contract in `domain-user.api` would force `domain-photo` to declare `implementation(domain-user)` while `domain-user` still needs `implementation(domain-photo)` (`UserResponse.photo` is typed on the photo-internal `PhotoResponse` DTO and `UserMapper` reads via `PhotoQueryPort`) — a hard Gradle module cycle that fails the build. Instead the port lives in the consumer-owned `domain.photo.api` package (same precedent as `CommentPostPort`, `Notification*Port`), implemented by `domain-user/adapter/UserProfileAdapter`. Same method surface (`currentUserId`, `setProfilePhoto`); `PhotoServiceImpl` + `PhotoServiceImplTest` re-import. Delete the old shared port. Runtime direction stays `photo → user` one-way and core loses the domain-flavored SPI — all decision goals met with zero cycle. (Migrating `UserResponse.photo` off the photo DTO to drop the `user → photo` Gradle edge is deferred as a REST-shape decision.)
   - `domain-photo` gains NO new domain Gradle edge (it consumes its own `api` + `core-eventing` for the cleanup listener) — leaf status preserved at build level; record in `01-dependency-rules.md` cycle table.
   - Remove now-unneeded `@Lazy` on the `PhotoServiceImpl` ctor (both directions of the bean cycle are gone after the `UserMapper` fix above).
5. **Relocate `WebSocketUserPort`** (outstanding Rec. 4, safe): `core-shared/ports/` → `core-messaging/.../port/` (consumer owns the interface — true DIP). Touch `WebSocketConfig`, `CustomHandshakeHandler`, `SocketEventListener`, `WebSocketUserAdapter` + test. The `domain-user → core-messaging` edge already exists, so no cycle.
6. Verify: `./gradlew :domain:domain-user:test :domain:domain-photo:test :core:core-messaging:test`; ArchUnit updated (photo may depend on `domain.user.api` only; user imports photo only via `domain.photo.api`); IT: delete-user → photo rows gone after event; no concrete cross-module `PhotoService` imports remain in `domain-user`.

## Phase 5 — Generic String/URN `contentType` (reaction engine reusability)

Verified blast radius: `EntityType` enum (`POST,COMMENT,MESSAGE,USER`) + `ReactionType` (`LIKE,DISLIKE`) imported by `Reaction`, `Photo`, `Notification`, `ReactionServiceImpl`, `MessageServiceImpl.persistPhotoEntity`, `CommentMapper`, `NotificationService/Controller/Listener` (`switch` on enum + `toNotificationType()`), `ReactionAddedEvent`, plus ~15 test files.

- **Model change (no DB rename yet):** `Reaction.contentType: EntityType → String contentUrn` (e.g. `urn:quietspace:post:{id}`; helper `ContentUrn.of("post", id)` in `domain-reaction.api`), `reactionType: ReactionType → String reactionKind` (`"like"`/`"dislike"`, validated against allowlist). Same for `Photo.entityType → String entityKind`, `Notification.contentType → String`, `ReactionAddedEvent.contentType/reactionType → String`.
  - JPA: keep column names; change `@Enumerated` → `varchar`; Flyway: widen/convert existing enum columns (centralized migration in `quietspace-app/.../db/migration`, idempotent `V{next}__*.sql`).
  - `EventSerializer`: add backward-compat deserializer accepting old enum JSON (`POST` → `urn:quietspace:post`) for in-flight outbox rows; round-trip test.
- **Logic updates:** `Reaction.create()` validates non-blank URN/kind instead of non-null enum; `NotificationEventListener.onReactionAdded` + `toNotificationType()` switch on URN prefix (`urn:quietspace:comment` → `COMMENT_REACTION`, etc.), unknown prefix → `IllegalArgumentException` (preserves current default-branch behavior); `ReactionServiceImpl` count/list signatures take `String`.
- **Delete** `core-shared/enums/EntityType.java`, `ReactionType.java`. Keep `Role`/`Permission` (security) and `StatusType` (generic presence) in slimmed `core-shared`.
- Verify: `ReactionFlowIT`, `NotificationMapper/EventListenerTests`, `PhotoServiceImplTest`, `CommentMapperTest`, `PostMapperTest` updated to URN strings; ArchUnit: zero `core.shared.enums.EntityType|ReactionType` imports; future `domain-article` needs zero reaction changes (add test asserting an arbitrary URN is accepted).

## Phase 6 — `domain-user` partition + final ArchUnit expansion (no rework)

`core-data` hydration and base ArchUnit already landed in Phase 2, so this phase touches neither `core-eventing` imports nor bottom-tier boundaries.

- **User aggregate partition (orig. domain Rec. 4, no new module):** split `domain-user` internals into `auth/`, `profile/`, `social/`, `settings/`, `token/` per `docs/plans/extract-domain-iam-module.md`; keep the `User` entity but ensure the login path never eager-loads `followings`/`followers` (LAZY + `@EntityGraph`/projection test).
- **Final `api/`-isolation ArchUnit expansion (orig. domain Rec. 3):** extend the Phase 2 baseline to a global rule — `domain-A → domain-B` production code may import only `dev.thural.quietspace.domain.b.api..` or consumer-owned `port..`; forbid `..service|repository|controller|entity-root|adapter..` + any cross-module `*Repository` (generalize `DomainPostArchitectureRulesTest.has_no_cross_module_repository_dependency`). This is what makes `domain-post`'s 5-domain fan-out safe. Phase 4 already complies (both `user → photo` edges go through `api/`/events), so no retrospective fixes.
- Docs per phase: `core-module-apis.md`, `domain-module-contracts.md`, `events.md` (new `UserDeletedEvent`, URN scheme), `docs/modules/**`, `module-rules/{README,01,03}` port-location rules.

## Optimized execution order (no cascading rework, each green on `./gradlew check` + app ITs)

```text
PR1 (Phase 1) ──> PR2 (Phase 2) ──> PR3 (Phase 3) ──> PR4 (Phase 4) ──> PR5 (Phase 5) ──> PR6 (Phase 6)
JWT Cleanup      core-data +         infra-mail        Cycle Break +      URN Stringify +    User Partition +
                 core-eventing +                       Port Relocation    Enum Deletion      Final ArchUnit
                 Initial ArchUnit
```

1. PR1: Phase 1 (JWT delete).
2. PR2: Phase 2 (`core-data` hydration + `core-eventing` extract + base ArchUnit).
3. PR3: Phase 3 (`infra-mail`).
4. PR4: Phase 4 (`UserDeletedEvent` + write/read edge fix via `PhotoQueryPort` + port moves + `WebSocketUserPort`).
5. PR5: Phase 5 (URN — largest test churn; needs Flyway migration).
6. PR6: Phase 6 (user partition + final `api/`-isolation ArchUnit).

Why this order: `BaseEntity` lands before outbox entities extend it (no Phase 6 rewrite of `core-eventing`); guardrails are active from PR2 so PR3–PR5 leaks are caught at author time, not retrospectively; the `UserMapper → PhotoService` read edge is fixed in the same PR as the write edge (no second touch of `domain-user` when ArchUnit tightens).

Rollback per PR is independent except PR4 → PR5 ordering (URN change assumes eventing lives in `core-eventing`).

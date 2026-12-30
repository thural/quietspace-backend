# Plan: Data-Oriented Programming Refactoring for quietspace-backend

## Overview

Apply Data-Oriented Programming (DOP) — immutable records, sealed interfaces, record patterns, exhaustive switch expressions — to the backend boundaries where closed sets of variants and decision logic currently live in mutable classes, string fields, and `default` branches.

Goal: make illegal states unrepresentable, eliminate unnecessary null checks, and turn runtime variant-miss bugs into compile-time failures.

Scope is deliberately bounded to the highest-impact areas identified in the application analysis:

1. **Domain events & outbox** (`core-eventing`, `core-messaging`) — mutable event subclasses, string `eventType`, reflective class registry, later mutation of aggregate identity.
2. **Notification targeting** (`domain-notification`) — independent `contentId`/`contentType`/`notificationType` columns, duplicate recipient resolution, message content wrongly mapped to `COMMENT`.
3. **WebSocket protocol** (`core-messaging`, `domain-message`) — mutable `BaseEvent`/`ChatEvent`, untyped `Object eventBody`, variant changed via setters after construction.
4. **Expected operation results** (`domain-user`) — `refreshToken` returns a partial `AuthResponse` for expected failures instead of an explicit outcome.
5. **Typed domain values & record DTOs** (`domain-reaction`, `domain-post`, `domain-message`, `domain-user`) — stringly typed `contentType`/`reactionType`, mutable Lombok DTOs.
6. **API problem model** (`core-web`) — mutable `CustomErrorResponse` with `Object data`, inconsistent handler construction.

Out of scope: JPA entities (`Post`, `Notification`, `Chat`, `User`), repositories, and SQL read models remain classes — they require mutable managed state and proxy compatibility. Blanket conversion of every API DTO to a record is out of scope; only DTOs that participate in a decision boundary or are read-only payloads are converted.

---

## Guiding rules (from existing docs)

- Unit tests: `docs/guides/tests/unit-test-guidelines.md` — `@ExtendWith(MockitoExtension.class)`, `@Mock` + `@InjectMocks`, AAA pattern, `methodName_givenScenario_shouldExpectedBehavior`, behavior-based assertions, real value objects (never mock DTOs/entities/`String`/`UUID`).
- Integration tests: `docs/guides/tests/integration-test-guidelines.md` — `*IT.java` suffix, `@SpringBootTest` + Testcontainers for full-context flows, slice annotations for focused tests, no mocking repositories in ITs.
- Module dependencies: `docs/rules/module-rules/01-dependency-rules.md` — no `core → domain`, domain → domain only via `api/` or consumer-owned `port/`, DAG must hold.
- Every major step ends with: targeted tests → commit → (if qualifying) documentation update. No emojis in commit messages.
- Java 21: records, sealed interfaces, record patterns, exhaustive switch expressions. No `default` branch where the compiler can verify exhaustiveness.

---

## Decisions (locked)

1. **Domain events become a sealed hierarchy of records.** `DomainEvent` is replaced by `sealed interface DomainEvent` with one record per event type. Envelope metadata (`eventId`, `occurredAt`, `aggregateId`, `eventType`) lives in a separate `EventEnvelope` record so events stay immutable facts — aggregate identity is supplied at publication time, not mutated afterwards.
2. **Serialization stays backward compatible.** Existing outbox rows and broker messages keep working via a compatibility decoder that maps legacy string payloads/URNs to the new sealed model. Unknown event types are rejected to a dead-letter path, not silently dropped.
3. **Notification targeting parses to a sealed `ContentTarget` once.** The URN → target parsing happens at the listener boundary; recipient resolution is an exhaustive switch over `ContentTarget`. Historical flat columns are preserved via a mapper; no schema rename in this plan.
4. **WebSocket splits into separate command and event hierarchies.** Inbound `ChatCommand` records and outbound `ChatServerEvent` records are distinct. Failures produce `CommandRejected`, never a mutated event.
5. **Expected failures become sealed results.** `AuthService.refreshToken` (and activation) return sealed outcomes such as `Refreshed` / `RefreshRejected`; the controller maps exhaustively to HTTP statuses. Infrastructure and programming errors remain exceptions.
6. **Phases are ordered so each compiles and tests green before the next touches shared code.** Events first (foundational), then notification (depends on events), then WebSocket, then results, then typed values/DTOs, then problem model, then docs wrap-up.

---

## Phase 0 — Foundation: ADR, DOP conventions, test baseline

Purpose: record the decision, establish conventions so later PRs don't reopen style debates, and capture a passing baseline before any source change.

### Step 0.1 — Adopt DOP ADR

- Create `docs/adr/007-data-oriented-programming.md` (Accepted) covering: sealed records for events/messages/DTOs, exhaustive switch over sealed hierarchies, records vs classes (entities remain classes), backward-compat serialization, and where DOP is deliberately not applied.
- Reference: `docs/architecture/events.md`, `docs/architecture/modular-architecture-overview.md`, `docs/rules/module-rules/01-dependency-rules.md`.

### Step 0.2 — Create DOP coding conventions doc

- Create `docs/plans/dop-conventions.md` (or a section in the ADR) with:
  - When to use `record` vs `class` (data carrier → record; managed entity/service → class).
  - Sealed interface rules: `permits` list, no `default` in exhaustive switches, record patterns in `case`.
  - Backward-compat decoding contract for outbox/broker payloads.
  - Test conventions for sealed hierarchies: one unit test per variant, parameterized error cases, exhaustive-switch compile-coverage is the safety net (a new variant breaks the build, not a test).
  - Commit message style: short, descriptive, no emojis.

### Step 0.3 — Capture baseline tests

- Run targeted existing tests to confirm they pass before changes:
  - `./gradlew :core:core-eventing:test :core:core-messaging:test :domain:domain-notification:test :domain:domain-message:test :domain:domain-user:test :domain:domain-reaction:test :core:core-web:test`
- Record which test classes exist so each later phase knows what to extend vs. create:
  - `EventSerializerTest`, `TransactionalEventPublisherTest`, `DomainEventTest` (+ per-event tests)
  - `NotificationEventListenerTest`, `NotificationServiceImplTest`, `NotificationMapperTest`
  - `WebSocketFlowIT`, `MessageFlowIT`
  - `AuthFlowIT`, `UserFlowIT`, `AdminFlowIT`
  - `ReactionFlowIT`
  - `GlobalExceptionHandler` (no dedicated test found — create)

### Verification & commit

- `./gradlew :core:core-eventing:test :core:core-messaging:test :domain:domain-notification:test :domain:domain-message:test :domain:domain-user:test :domain:domain-reaction:test :core:core-web:test` all green.
- Commit: `feat(plan): adopt DOP conventions and record test baseline`
- Documentation: ADR 007 + `docs/plans/dop-conventions.md` created.

---

## Phase 1 — Domain events as immutable sealed records (core-eventing)

Purpose: foundational change. All downstream consumers (notification, visibility projector, outbox poller) depend on `DomainEvent`. Doing this first prevents reopening every consumer later.

### Step 1.1 — Define sealed DomainEvent hierarchy

- `core/core-eventing/.../DomainEvent.java`: replace mutable abstract class with `sealed interface DomainEvent` permitting all event records.
- Records: `UserRegistered`, `UserDeleted`, `UserFollowed`, `UserUnfollowed`, `UserPrivacyChanged`, `PostCreated`, `CommentCreated`, `MessageSent`, `ReactionAdded`. Each carries only its domain payload.
- `EventEnvelope` record: `eventId`, `occurredAt`, `aggregateId`, `aggregateType`, `eventType`, `payload(DomainEvent)`.
- Default constructor no longer sets `eventType` via mutation; the publisher assigns envelope metadata.

Files touched:
- `core/core-eventing/src/main/java/dev/thural/quietspace/core/eventing/DomainEvent.java`
- `core/core-eventing/src/main/java/dev/thural/quietspace/core/eventing/UserRegisteredEvent.java` (→ record)
- `core/core-eventing/src/main/java/dev/thural/quietspace/core/eventing/UserDeletedEvent.java` (→ record)
- `core/core-eventing/src/main/java/dev/thural/quietspace/core/eventing/UserFollowedEvent.java` (→ record)
- `core/core-eventing/src/main/java/dev/thural/quietspace/core/eventing/UserUnfollowedEvent.java` (→ record)
- `core/core-eventing/src/main/java/dev/thural/quietspace/core/eventing/UserPrivacyChangedEvent.java` (→ record)
- `core/core-eventing/src/main/java/dev/thural/quietspace/core/eventing/PostCreatedEvent.java` (→ record)
- `core/core-eventing/src/main/java/dev/thural/quietspace/core/eventing/CommentCreatedEvent.java` (→ record)
- `core/core-eventing/src/main/java/dev/thural/quietspace/core/eventing/MessageSentEvent.java` (→ record)
- `core/core-eventing/src/main/java/dev/thural/quietspace/core/eventing/ReactionAddedEvent.java` (→ record)
- `core/core-eventing/src/main/java/dev/thural/quietspace/core/eventing/EventEnvelope.java` (new)

### Step 1.2 — Update EventSerializer with exhaustive switch

- Replace string→class registry map with exhaustive `switch (event)` over `DomainEvent` records for serialization type tag.
- Deserialize: read `eventType`, then exhaustive switch to instantiate the matching record; unknown `eventType` → `IllegalArgumentException` (dead-letter path at consumer).
- Backward-compat: legacy JSON field names map to record components via Jackson `@JsonCreator`/`@JsonProperty` or a small upcast adapter.

Files touched:
- `core/core-eventing/src/main/java/dev/thural/quietspace/core/eventing/EventSerializer.java`

### Step 1.3 — Update TransactionalEventPublisher (no mutation)

- `publish(T event)` builds `EventEnvelope` with aggregate metadata from arguments; no `setAggregateType`/`setAggregateId` mutation on the event.
- `publishFromEntity` removed or refactored to pass entity id/type into the envelope constructor.

Files touched:
- `core/core-eventing/src/main/java/dev/thural/quietspace/core/eventing/TransactionalEventPublisher.java`

### Step 1.4 — Update callers and outbox/publisher path

- `AuthService.register`, `sendValidationEmail`, `PostService.createPost`, `CommentService.createComment`, `ReactionService.addReaction`, `MessageService.sendMessage`, `UserService.followUser/unfollowUser/saveProfileSettings` construct immutable event records and pass aggregate metadata to the publisher.
- `OutboxEventPublisher.normalizePayload` keeps unwrapping double-encoded JSON (existing behavior preserved).
- `DomainEventConsumer` publishes `EventEnvelope` (or the event payload) to `ApplicationEventPublisher`.

Files touched:
- `domain/domain-user/src/main/java/dev/thural/quietspace/domain/user/auth/AuthService.java`
- `domain/domain-post/src/main/java/dev/thural/quietspace/domain/post/PostServiceImpl.java`
- `domain/domain-comment/src/main/java/dev/thural/quietspace/domain/comment/CommentServiceImpl.java`
- `domain/domain-reaction/src/main/java/dev/thural/quietspace/domain/reaction/ReactionServiceImpl.java`
- `domain/domain-message/src/main/java/dev/thural/quietspace/domain/message/MessageServiceImpl.java`
- `domain/domain-user/src/main/java/dev/thural/quietspace/domain/user/UserServiceImpl.java`
- `domain/domain-post/src/main/java/dev/thural/quietspace/domain/post/PostVisibilityProjector.java`
- `core/core-messaging/src/main/java/dev/thural/quietspace/core/messaging/DomainEventConsumer.java`
- `core/core-messaging/src/main/java/dev/thural/quietspace/core/messaging/OutboxEventPublisher.java`

### Tests (extend existing, create missing)

- `EventSerializerTest`: round-trip for every event record; legacy `eventType` string deserializes; unknown type throws.
- `TransactionalEventPublisherTest`: envelope created in same TX, rollback on failure, no post-construction mutation.
- Per-event tests (`UserRegisteredEventTest`, etc.): immutability (no setters), `equals`/`hashCode`/`toString` generated, record component accessors.
- `DomainEventConsumerTest` (unit): dispatches deserialized event to `ApplicationEventPublisher`; malformed payload → `AmqpRejectAndDontRequeueException`.

### Verification & commit

- `./gradlew :core:core-eventing:test :core:core-messaging:test`
- Plus affected domain modules compile: `./gradlew :domain:domain-user:compileJava :domain:domain-post:compileJava :domain:domain-comment:compileJava :domain:domain-reaction:compileJava :domain:domain-message:compileJava`
- Commit: `refactor(core-eventing): model domain events as sealed immutable records`
- Documentation: update `docs/architecture/events.md` with sealed model + envelope; note backward-compat decoding.

---

## Phase 2 — Notification targeting: sealed ContentTarget + exhaustive recipient resolution

Purpose: builds on Phase 1 (events are sealed records). The notification listener currently switches on string content URNs and resolves recipients twice with divergent paths.

### Step 2.1 — Define sealed ContentTarget hierarchy

- `domain/domain-notification/.../ContentTarget.java`: `sealed interface ContentTarget` permitting `PostTarget`, `CommentTarget`, `MessageTarget`, `UserTarget` records.
- Parse helper: `ContentTarget.parse(String contentUrn)` → exhaustive switch over URN prefix (`urn:quietspace:post`, `urn:quietspace:comment`, `urn:quietspace:message`, `urn:quietspace:user`); legacy bare enum (`POST`, `COMMENT`, `MESSAGE`, `USER`) maps to canonical URN once here; unknown → `IllegalArgumentException`.

Files touched:
- `domain/domain-notification/src/main/java/dev/thural/quietspace/domain/notification/ContentTarget.java` (new)
- `domain/domain-notification/src/main/java/dev/thural/quietspace/domain/notification/PostTarget.java` (new)
- `domain/domain-notification/src/main/java/dev/thural/quietspace/domain/notification/CommentTarget.java` (new)
- `domain/domain-notification/src/main/java/dev/thural/quietspace/domain/notification/MessageTarget.java` (new)
- `domain/domain-notification/src/main/java/dev/thural/quietspace/domain/notification/UserTarget.java` (new)

### Step 2.2 — Exhaustive recipient resolution

- `NotificationEventListener`: replace `normalizeContentType` + `toNotificationType` string switches with `ContentTarget.parse` + exhaustive `switch (target)` for recipient ID.
- Resolve recipient **once** per event; pass to both persistence and WebSocket send (remove the duplicate second resolution).
- Message content: instead of mapping to `COMMENT`, produce `MessageTarget` and require chat-participant audience logic (or explicit `UnsupportedTarget` variant) — do not silently misroute.

Files touched:
- `domain/domain-notification/src/main/java/dev/thural/quietspace/domain/notification/NotificationEventListener.java`
- `domain/domain-notification/src/main/java/dev/thural/quietspace/domain/notification/NotificationServiceImpl.java` (shared `getRecipientId` switch)

### Step 2.3 — Keep NotificationType as enum (label-only)

- `NotificationType` remains an enum (variants differ by label, not data). No sealed conversion needed here — demonstrates selective DOP application.

Files touched: none (documentation only), unless `Notification` entity mapping changes — out of scope (JPA entity stays a class).

### Tests (extend existing, create missing)

- `NotificationEventListenerTest`: each sealed event variant → correct `ContentTarget`, correct notification type, correct recipient, idempotency via `processed_events`.
- `NotificationServiceImplTest`: `getRecipientId` exhaustive over `ContentTarget`; unknown target throws.
- `ContentTargetTest` (unit): parse canonical URNs, legacy bare enums, unknown input throws.
- Parameterized test for all content-type URN prefixes.

### Verification & commit

- `./gradlew :domain:domain-notification:test`
- Commit: `refactor(domain-notification): sealed ContentTarget with exhaustive recipient resolution`
- Documentation: update `docs/modules/domain/domain-notification.md` (target model, recipient resolution); `docs/architecture/events.md` if consumer routing changes.

---

## Phase 3 — WebSocket protocol: separate ChatCommand / ChatServerEvent sealed hierarchies

Purpose: `BaseEvent`/`ChatEvent` are mutable, hold untyped `Object eventBody`, and change variant via setters after construction (e.g. `setType(EXCEPTION)` in the delete path). Split inbound commands from outbound events.

### Step 3.1 — Define sealed command and event hierarchies

- `core/core-messaging/.../event/message/ChatCommand.java`: `sealed interface ChatCommand` permitting `SendMessage`, `DeleteMessage`, `MarkMessageSeen`, `JoinChat`, `LeaveChat`, `ChangeTypingStatus` records.
- `core/core-messaging/.../event/message/ChatServerEvent.java`: `sealed interface ChatServerEvent` permitting `MessagePosted`, `MessageDeleted`, `MessageSeen`, `MemberJoined`, `MemberLeft`, `TypingChanged`, `CommandRejected` records.
- `CommandRejected` carries `reason` + optional original payload; never reuses a mutation event.

Files touched:
- `core/core-messaging/src/main/java/dev/thural/quietspace/core/messaging/event/message/ChatCommand.java` (new)
- `core/core-messaging/src/main/java/dev/thural/quietspace/core/messaging/event/message/ChatServerEvent.java` (new)
- `core/core-messaging/src/main/java/dev/thural/quietspace/core/messaging/event/message/SendMessage.java` (new)
- ... one record per command/event variant

### Step 3.2 — Refactor ChatWebSocketController

- `@MessageMapping` methods accept `ChatCommand` records (principal-derived `actorId`, not client-supplied).
- Return `ChatServerEvent`; a service/adapter decides STOMP destination per variant.
- Exception handling inside a handler produces `CommandRejected` via exhaustive switch, not `setType(EXCEPTION)` on a reused mutable event.

Files touched:
- `domain/domain-message/src/main/java/dev/thural/quietspace/domain/message/controller/ChatWebSocketController.java`

### Step 3.3 — Refactor SocketEventListener (presence)

- `SessionConnectEvent`/`SessionDisconnectEvent` emit typed presence records (`UserOnline`, `UserOffline`) instead of generic `BaseEvent` with `EventType.CONNECT`/`DISCONNECT`.
- `EventType` enum retained only where it still fits (or deprecated in favor of the sealed event variants).

Files touched:
- `core/core-messaging/src/main/java/dev/thural/quietspace/core/messaging/event/listener/SocketEventListener.java`
- `core/core-messaging/src/main/java/dev/thural/quietspace/core/messaging/event/EventType.java` (review/reduce scope)

### Tests (extend existing, create missing)

- `ChatWebSocketControllerTest` (unit, Mockito): each `ChatCommand` variant → correct `ChatServerEvent`; service failure → `CommandRejected` with reason.
- `SocketEventListenerTest` (unit): connect → `UserOnline`, disconnect → `UserOffline`, principal extraction.
- `WebSocketFlowIT` (existing full-context): STOMP connect/disconnect, send/private message, delete, seen, join/leave, typing — verify wire payloads match sealed records.
- Keep `EventSerializerTest` updated if `EventType` is still serialized anywhere.

### Verification & commit

- `./gradlew :domain:domain-message:test :core:core-messaging:test`
- `./gradlew :app:quietspace-app:integrationTest` (WebSocketFlowIT) — targeted, not full suite.
- Commit: `refactor(core-messaging,domain-message): split WebSocket into sealed ChatCommand/ChatServerEvent`
- Documentation: update `docs/modules/core/core-messaging.md` (WebSocket protocol); `docs/architecture/events.md` (WS event variants).

---

## Phase 4 — Expected operation results: sealed result types (domain-user)

Purpose: `AuthService.refreshToken` collapses expected failures (bad header, blacklisted, invalid, replay) into a partial `AuthResponse` returned with HTTP 200. Expected business outcomes become explicit sealed outcomes.

### Step 4.1 — Define sealed refresh result

- `domain/domain-user/.../auth/TokenRefreshResult.java`: `sealed interface TokenRefreshResult` permitting `TokenRefreshed`, `RefreshRejected` records.
- `RefreshRejected` carries `RejectionReason` (enum: `missing_header`, `blacklisted`, `invalid`, `expired`, `replay_detected`) — internal reasons, not leaked publicly.

Files touched:
- `domain/domain-user/src/main/java/dev/thural/quietspace/domain/user/auth/TokenRefreshResult.java` (new)
- `domain/domain-user/src/main/java/dev/thural/quietspace/domain/user/auth/RejectionReason.java` (new, or reuse existing exception enum)

### Step 4.2 — Refactor AuthService.refreshToken

- Return `TokenRefreshResult` instead of partial `AuthResponse`.
- All branches (missing header, blacklisted, invalid, replay, success) become exhaustive switch cases; no silent 200-with-failure-message.

Files touched:
- `domain/domain-user/src/main/java/dev/thural/quietspace/domain/user/auth/AuthService.java`

### Step 4.3 — Controller maps result exhaustively

- `AuthController.refreshToken` switches on `TokenRefreshResult` → `200 + tokens` or `401` (reason mapped to generic message).

Files touched:
- `domain/domain-user/src/main/java/dev/thural/quietspace/domain/user/auth/controller/AuthController.java`

### Step 4.4 — (Optional, same phase if scoped) Activation outcome

- `activateAccount` / `resendActivationToken` return sealed `ActivationResult` (`Activated`, `Expired`, `AlreadyActivated`, `InvalidToken`) instead of throwing `RuntimeException` for control flow.

Files touched:
- `domain/domain-user/src/main/java/dev/thural/quietspace/domain/user/auth/AuthService.java`
- `AuthController.java`

### Tests (extend existing, create missing)

- `AuthServiceTest` (unit): refresh success → `TokenRefreshed`; missing/blacklisted/invalid/expired/replay → `RefreshRejected` with correct reason; no HTTP concerns in unit test.
- `AuthControllerTest` (slice, `@WebMvcTest`): result → correct status (200 vs 401); body shape.
- Existing `AuthFlowIT` still green (end-to-end refresh flow).

### Verification & commit

- `./gradlew :domain:domain-user:test`
- Commit: `refactor(domain-user): sealed TokenRefreshResult for expected refresh outcomes`
- Documentation: update `docs/modules/domain/domain-user.md` (auth outcome model).

---

## Phase 5 — Typed domain values & record DTOs

Purpose: lower-risk, broader cleanup. Replace stringly typed values and mutable DTOs at decision boundaries. Done after events/notification/WebSocket so those models are stable and DTO conversions don't churn twice.

### Step 5.1 — ReactionType + content kind typing

- `domain/domain-reaction/.../ReactionType.java` enum (`LIKE`, `DISLIKE`) replaces `String reactionType` in `ReactionRequest`, `Reaction`, `ReactionAddedEvent`.
- Content kind via `ContentTarget`-style URN or enum where fixed (post/comment/message).
- `ReactionServiceImpl.getReactionsByContentIdAndReactionType` no longer hardcodes `"like"`.

Files touched:
- `domain/domain-reaction/src/main/java/dev/thural/quietspace/domain/reaction/dto/ReactionRequest.java`
- `domain/domain-reaction/src/main/java/dev/thural/quietspace/domain/reaction/Reaction.java`
- `domain/domain-reaction/src/main/java/dev/thural/quietspace/domain/reaction/ReactionServiceImpl.java`
- `core/core-eventing/.../ReactionAddedEvent.java` (already a record from Phase 1 — update field type)

### Step 5.2 — Convert read-only API DTOs to records

- `AuthResponse`, `NotificationResponse`, `PostSummaryDTO`, `ReactionSummaryDTO`, `MessageResponse`, `ChatResponse`, `UserSummaryDTO` → `record` where they are constructed once and never mutated.
- Keep Lombok `@Builder` DTOs that require mutation (multipart upload, patch requests) as classes.

Files touched (selective):
- `domain/domain-user/src/main/java/dev/thural/quietspace/domain/user/auth/dto/AuthResponse.java`
- `domain/domain-notification/src/main/java/dev/thural/quietspace/domain/notification/dto/NotificationResponse.java`
- `domain/domain-post/src/main/java/dev/thural/quietspace/domain/post/api/dto/PostSummaryDTO.java`
- `domain/domain-reaction/src/main/java/dev/thural/quietspace/domain/reaction/api/dto/ReactionSummaryDTO.java`
- `domain/domain-message/src/main/java/dev/thural/quietspace/domain/message/dto/MessageResponse.java`
- `domain/domain-chat/src/main/java/dev/thural/quietspace/domain/chat/dto/ChatResponse.java`
- `domain/domain-user/src/main/java/dev/thural/quietspace/domain/user/api/dto/UserSummaryDTO.java`

### Step 5.3 — Typed problem data (prelude to Phase 6)

- Replace `Object data` in exception carriers with typed fields where a fixed shape exists (e.g. validation field errors as a record list). Keep `Object` only where truly dynamic.

Files touched:
- `core/core-shared/src/main/java/dev/thural/quietspace/core/shared/exception/CustomErrorException.java`
- `core/core-shared/src/main/java/dev/thural/quietspace/core/shared/model/CustomErrorResponse.java`

### Tests (extend existing, create missing)

- `ReactionServiceImplTest`: `ReactionType` validation, no hardcoded `"like"`.
- `ReactionFlowIT`: like/dislike round-trip via API.
- Controller slice tests for converted DTOs (serialization shape unchanged).
- Existing `NotificationMapperTest`, `PostMapperTest`, `MessageMapperTest` updated for record constructors.

### Verification & commit

- `./gradlew :domain:domain-reaction:test :domain:domain-notification:test :domain:domain-post:test :domain:domain-message:test :domain:domain-user:test :domain:domain-chat:test`
- Commit: `refactor(domain-*): typed reaction values and record API DTOs`
- Documentation: update `docs/modules/domain/domain-reaction.md`, `domain-message.md`, `domain-post.md`.

---

## Phase 6 — API problem model standardization (core-web)

Purpose: `CustomErrorResponse` carries mutable `Object data` and a stack-trace field; `GlobalExceptionHandler` constructs responses inconsistently across 15+ handlers.

### Step 6.1 — Sealed API problem model

- `core/core-shared/.../model/ApiProblem.java`: `sealed interface ApiProblem` permitting `ValidationProblem`, `AuthProblem`, `NotFoundProblem`, `ConflictProblem`, `InternalProblem` records.
- Each record carries fixed, typed fields (timestamp, status, code, message, optional typed detail).

Files touched:
- `core/core-shared/src/main/java/dev/thural/quietspace/core/shared/model/ApiProblem.java` (new)
- `core/core-shared/src/main/java/dev/thural/quietspace/core/shared/model/ValidationProblem.java` (new)
- ... one record per problem variant

### Step 6.2 — Consolidate GlobalExceptionHandler

- One mapper from exception → `ApiProblem`; exhaustive `switch` over exception type; consistent timestamp/status/body shape.
- Remove `stackTrace` and `Object data` from the public response model (or move to a sealed internal diagnostic variant not serialized to clients).

Files touched:
- `core/core-web/src/main/java/dev/thural/quietspace/core/web/GlobalExceptionHandler.java`

### Tests (create missing)

- `GlobalExceptionHandlerTest` (unit): each exception type → correct `ApiProblem` variant, status, and body; validation errors produce `ValidationProblem` with field entries.

### Verification & commit

- `./gradlew :core:core-web:test :core:core-shared:test`
- Commit: `refactor(core-web,core-shared): sealed ApiProblem model in exception handler`
- Documentation: update `docs/modules/core/core-web.md`.

---

## Phase 7 — Documentation wrap-up + final verification

Purpose: every major step that qualifies gets its docs updated; final regression on affected modules.

### Step 7.1 — Update ADR 007 status and cross-references

- Mark ADR 007 `Accepted`; add "Related changes" section listing all touched modules and where each DOP pillar is applied.

### Step 7.2 — Update system design principles

- `docs/rules/system-rules/01-system-design-principles.md`: add DOP section (records for data, sealed for closed variants, exhaustive switch, entities remain classes, backward-compat decoding).

### Step 7.3 — Update module contracts / events docs

- `docs/architecture/events.md`: sealed event catalog, envelope, backward-compat decoder, ContentTarget.
- `docs/architecture/modular-architecture-review.md`: note DOP boundary guidelines if applicable.

### Step 7.4 — Final targeted verification

- `./gradlew :core:core-eventing:test :core:core-messaging:test :core:core-shared:test :core:core-web:test :domain:domain-notification:test :domain:domain-message:test :domain:domain-user:test :domain:domain-reaction:test :domain:domain-post:test :domain:domain-chat:test`
- `./gradlew :app:quietspace-app:integrationTest` (WebSocketFlowIT, NotificationFlowIT, AuthFlowIT, MessageFlowIT, ReactionFlowIT — the ITs that touch changed boundaries)
- Do **not** run the full `./gradlew check` here unless the reviewer requests it; the plan's rule is targeted tests per step.

### Commit

- Commit: `docs: record DOP refactoring decisions and update affected module docs`
- No further source change after this commit in the plan scope.

---

## Execution order summary (PR sequence)

```
PR0  Phase 0: ADR 007 + DOP conventions + test baseline
PR1  Phase 1.1-1.4: sealed DomainEvent records + envelope + serializer + publisher + callers
PR2  Phase 2.1-2.3: sealed ContentTarget + exhaustive notification recipient resolution
PR3  Phase 3.1-3.3: sealed ChatCommand / ChatServerEvent + WebSocket controller + listener
PR4  Phase 4.1-4.4: sealed TokenRefreshResult (+ ActivationResult) in AuthService
PR5  Phase 5.1-5.3: typed ReactionType + record API DTOs
PR6  Phase 6.1-6.2: sealed ApiProblem + consolidated GlobalExceptionHandler
PR7  Phase 7.1-7.4: docs wrap-up + final targeted verification
```

Each PR is independent enough to review and merge in order; PR1 must land before PR2 (notification switches on event variants), and PR1/PR3 should land before PR5 (DTO conversions assume stable event/WebSocket models).

## Rollback notes

- Phase 1 is the only phase with serialization compatibility risk; the backward-compat decoder in `EventSerializer` is the rollback knob — if a consumer breaks, legacy string routing can be re-enabled behind a feature flag without schema changes.
- Phases 2–7 are pure Java refactors with no Flyway/schema changes; revert is a git revert of the PR.

---

## Review checklist (for the reviewer)

- [ ] ADR 007 and conventions doc created
- [ ] Baseline tests pass before any change
- [ ] Each phase's targeted tests run and pass before its commit
- [ ] Missing tests written per unit/integration guidelines before commit
- [ ] Commit messages short, descriptive, no emojis
- [ ] Documentation updated for every qualifying phase
- [ ] No JPA entities converted to records (entities remain classes)
- [ ] Module dependency rules respected (no new core→domain or cross-module internal imports)

# Plan: DOP Record Validation Unification and Remaining Cleanup

## Overview

Unify null-validation style across all DOP-introduced records to `Objects.requireNonNull(...)` in compact constructors, add Bean Validation to inbound API/WebSocket DTOs, and run final targeted verification. This is the final cleanup phase after Phases 0–7 of the DOP refactoring.

Scope is deliberately small: no new sealed variants, no opaque IDs, no `Optional` retrofits, no schema changes. Only validation style unification, inbound DTO annotations, and verification.

## Guiding rules (from existing docs)

- Unit tests: `docs/guides/tests/unit-test-guidelines.md` — `@ExtendWith(MockitoExtension.class)`, `@Mock` + `@InjectMocks`, AAA pattern, `methodName_givenScenario_shouldExpectedBehavior`, behavior-based assertions.
- Integration tests: `docs/guides/tests/integration-test-guidelines.md` — `*IT.java` suffix, `@SpringBootTest` + Testcontainers for full-context flows, slice annotations for focused tests, no mocking repositories in ITs.
- Module dependencies: `docs/rules/module-rules/01-dependency-rules.md` — DAG must hold.
- Every major step ends with: targeted tests → commit. No emojis in commit messages.
- Java 21: records, sealed interfaces, record patterns, exhaustive switch expressions.

## Decisions (locked)

1. **Null checks use `Objects.requireNonNull(field, "message")`** in compact constructors across all DOP records (events, envelope, API problems, auth results).
2. **Semantic constraints stay explicit**: blank code/message and status 400–599 remain `if` blocks throwing `IllegalArgumentException`. `Objects.requireNonNull` only handles null.
3. **Inbound DTOs** (`ChatCommand` variants, REST request records) get `@NotNull` / `@NotBlank` + Spring MVC framework validation.
4. **No opaque value-object IDs**; raw `UUID` stays.
5. **No `Optional` retrofits**; nulls stay handled via defensive copies / explicit checks.

## Phase 8 — Record validation unification and final DOP cleanup

Purpose: bring every DOP record to a single null-validation style, add framework validation to inbound DTOs, and run the Phase 7 verification suite to close out the refactoring.

### Step 8.1 — Unify `ApiProblem` variants to `Objects.requireNonNull`

- Change `ValidationProblem`, `AuthProblem`, `NotFoundProblem`, `ConflictProblem`, `InternalProblem` to use `Objects.requireNonNull` for `timestamp` (and any object fields) while keeping explicit blank/range checks.
- Keep `List.copyOf` defensive copy for `ValidationProblem.errors`.
- Preserve existing exception semantics: null → `NullPointerException`; blank/range → `IllegalArgumentException`.

Files touched:
- `core/core-shared/src/main/java/dev/thural/quietspace/core/shared/model/ValidationProblem.java`
- `core/core-shared/src/main/java/dev/thural/quietspace/core/shared/model/AuthProblem.java`
- `core/core-shared/src/main/java/dev/thural/quietspace/core/shared/model/NotFoundProblem.java`
- `core/core-shared/src/main/java/dev/thural/quietspace/core/shared/model/ConflictProblem.java`
- `core/core-shared/src/main/java/dev/thural/quietspace/core/shared/model/InternalProblem.java`

### Step 8.2 — Add Bean Validation to inbound DTOs

- Add `@NotNull` / `@NotBlank` to sealed `ChatCommand` variants (`SendMessage`, `DeleteMessage`, `MarkMessageSeen`, `JoinChat`, `LeaveChat`, `ChangeTypingStatus`).
- Add `@NotNull` / `@NotBlank` to REST request records where missing (`ReactionRequest`, `AuthRequest`, `RegistrationRequest`, `LoginRequest`, `TokenRequest`, `CreateChatRequest`, `UpdateChatRequest`, `TypingStatus`, `MessageRequest`).
- Verify `GlobalExceptionHandler` maps `ConstraintViolationException` / `MethodArgumentNotValidException` → `ValidationProblem`.

Files touched:
- `core/core-messaging/src/main/java/dev/thural/quietspace/core/messaging/event/message/ChatCommand.java` (+ variants)
- `domain/domain-message/src/main/java/dev/thural/quietspace/domain/message/dto/MessageRequest.java`
- `domain/domain-reaction/src/main/java/dev/thural/quietspace/domain/reaction/dto/ReactionRequest.java`
- `domain/domain-user/src/main/java/dev/thural/quietspace/domain/user/auth/dto/AuthRequest.java`
- `domain/domain-user/src/main/java/dev/thural/quietspace/domain/user/auth/dto/RegistrationRequest.java`
- `domain/domain-user/src/main/java/dev/thural/quietspace/domain/user/auth/dto/LoginRequest.java`
- `domain/domain-user/src/main/java/dev/thural/quietspace/domain/user/auth/dto/TokenRequest.java`
- `domain/domain-chat/src/main/java/dev/thural/quietspace/domain/chat/dto/CreateChatRequest.java`
- `domain/domain-chat/src/main/java/dev/thural/quietspace/domain/chat/dto/UpdateChatRequest.java`
- `domain/domain-chat/src/main/java/dev/thural/quietspace/domain/chat/dto/TypingStatus.java`

### Step 8.3 — Update `ApiProblemTest` for unified validation style

- Adjust null-timestamp tests to expect `NullPointerException` (consistent with `Objects.requireNonNull`).
- Keep blank code/message / status-range tests expecting `IllegalArgumentException`.

Files touched:
- `core/core-shared/src/test/java/dev/thural/quietspace/core/shared/model/ApiProblemTest.java`

### Step 8.4 — Add sealed-hierarchy compile-safety tests

- Add tests confirming exhaustive switches over `DomainEvent`, `ChatCommand`/`ChatServerEvent`, `ContentTarget`, and `ApiProblem` have no `default` fallthrough (adding a variant must break compilation at every decision point).

Files touched:
- `core/core-eventing/src/test/java/dev/thural/quietspace/core/eventing/DomainEventExhaustivenessTest.java` (new)
- `core/core-messaging/src/test/java/dev/thural/quietspace/core/messaging/event/message/ChatProtocolExhaustivenessTest.java` (new)
- `domain/domain-notification/src/test/java/dev/thural/quietspace/domain/notification/ContentTargetExhaustivenessTest.java` (new)

### Step 8.5 — Run full targeted verification suite

- Unit/module tests:
  `./gradlew :core:core-eventing:test :core:core-messaging:test :core:core-shared:test :core:core-web:test :domain:domain-notification:test :domain:domain-message:test :domain:domain-user:test :domain:domain-reaction:test :domain:domain-post:test :domain:domain-chat:test`
- Integration tests:
  `./gradlew :app:quietspace-app:integrationTest --tests "dev.thural.quietspace.websocket.WebSocketFlowIT" --tests "dev.thural.quietspace.notification.NotificationFlowIT" --tests "dev.thural.quietspace.auth.AuthFlowIT" --tests "dev.thural.quietspace.message.MessageFlowIT" --tests "dev.thural.quietspace.reaction.ReactionFlowIT" --tests "dev.thural.quietspace.security.SecurityFlowIT"`

### Verification & commit

- All targeted tests green.
- `git diff --check` clean; working tree reviewed.
- Commit: `refactor(core-shared,core-messaging,domain-*): unify record validation and add DTO validation`
- Documentation: no new docs required unless a module doc describes validation style; update `docs/modules/core/core-shared.md` if it mentions validation mechanics.

---

## Execution order summary

```
Step 8.1: Unify ApiProblem validation style
Step 8.2: Add Bean Validation to inbound DTOs
Step 8.3: Update ApiProblemTest
Step 8.4: Add sealed-hierarchy exhaustiveness tests
Step 8.5: Run full targeted verification suite
Commit: refactor(core-shared,core-messaging,domain-*): unify record validation and add DTO validation
```

## Rollback notes

- All changes are pure Java refactors with no Flyway/schema changes; revert is a git revert of the commit.

## Review checklist

- [ ] All null checks in DOP records use `Objects.requireNonNull`
- [ ] Semantic constraints (blank/range) remain explicit `IllegalArgumentException`
- [ ] Inbound DTOs carry `@NotNull` / `@NotBlank`
- [ ] `ApiProblemTest` updated and passing
- [ ] Sealed-hierarchy exhaustiveness tests added
- [ ] Full targeted verification suite green
- [ ] Commit message short, descriptive, no emojis

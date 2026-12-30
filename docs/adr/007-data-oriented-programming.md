# ADR 007: Data-Oriented Programming for Events, Messages, and API Boundaries

## Status
Accepted

## Context
Several backend boundaries model closed sets of variants using mutable classes, inheritance, untyped fields, and `default` branches:

- Domain events extend a mutable `DomainEvent` base class, carry `eventType` as a string, and are resolved through a string-to-class registry in `EventSerializer`.
- WebSocket payloads extend a mutable `BaseEvent` with an untyped `Object eventBody`; failures are represented by mutating an event's type after construction.
- Notification targeting stores `contentId`, `contentType`, and `notificationType` as independent fields, allowing invalid combinations and requiring duplicated string-based recipient resolution.
- Expected operation failures such as token refresh rejection return partial response objects instead of an explicit outcome.

These shapes defer variant-miss errors to runtime, hide illegal states behind convention, and make immutability and thread-safety properties accidental.

## Decision
Adopt Data-Oriented Programming (DOP) at data boundaries and decision points using Java 21 features:

1. **Immutable records** model events, commands, server events, targets, results, and read-only API payloads.
2. **Sealed interfaces** define closed sets of variants (domain event payloads, content targets, chat commands and server events, operation results, API problems). Exhaustive `switch` expressions over those interfaces omit `default` so adding a variant causes a compile failure at every decision point.
3. **Record patterns** deconstruct records directly in `case` labels when the decision needs component values.
4. **Native operations** stay in separate exhaustive switch expressions and small pure functions rather than being buried in mutable data objects.

Boundaries explicitly retained as classes:

- **JPA entities and repositories** (`Post`, `Notification`, `Chat`, `User`, etc.) need no-argument construction, mutable managed state, and proxy compatibility.
- **Spring services, listeners, and configuration beans** are behavior holders with injected dependencies, not data carriers.
- **SQL read models** such as feed visibility specifications remain query logic; representing them as sealed value objects would sacrifice pagination-safe SQL without improving safety.
- **Label-only enums** (for example `NotificationType`) remain enums.

Wire compatibility is preserved by decoding legacy JSON shapes into the new sealed model at the inbound boundary and by versioning or upcasting event payloads. Unknown external event types are rejected, not silently dropped. Serialization does not rely on default typing.

## Consequences
### Positive
- Invalid variant/field combinations become unrepresentable.
- Adding an event, command, event type, target, result, or problem forces all exhaustive handlers to compile or update.
- Events and messages are immutable and safe to share across threads.
- Decision logic is localized in exhaustive switches; runtime `default` branches and duplicated string parsing disappear from the domain model.
- Wire compatibility remains explicit rather than accidental through reflection.

### Negative
- Legacy payload decoding and event versioning add an explicit compatibility layer that must be maintained while old outbox rows or messages remain.
- Record-based Jackson binding requires constructor annotations or explicit codecs compared with no-argument Lombok classes.
- Exhaustive switches over a broad shared event union can over-couple unrelated consumers; event families or consumer-local interfaces may be needed.
- Sealed permitted subtypes must live in the same module (and, in the unnamed module used here, the same package).

### Neutral
- DOP is adopted incrementally by boundary; not every DTO is converted.
- Existing outbox and broker wire formats are preserved through adapters; no schema migration is required by the event model refactor itself.
- Tests target behavior per variant and rely on compiler exhaustiveness as an additional safety net.

## Alternatives Considered
- **Keep mutable classes and add validation**: rejected; illegal combinations remain representable and variant handling still needs runtime defaults.
- **Use Java enums for every closed set**: rejected; enums work for label-only categories but cannot carry variant-specific data without additional type fields. Enums remain where data shape is shared.
- **Use polymorphic Jackson default typing**: rejected; it couples domain records to wire details and introduces deserialization security and versioning concerns.
- **Record all DTOs and entities**: rejected; JPA and framework requirements make classes appropriate for entities and mutable request objects.

## Related Changes

Implemented incrementally by phase; see `docs/plans/dop-refactoring.md` and
`docs/plans/dop-conventions.md` for the execution record and conventions.

| Boundary / module | DOP change |
|---|---|
| Domain events (`core-eventing`) | `DomainEvent` sealed interface, immutable event records, separate `EventEnvelope`, legacy-compatible flat JSON decoding in `EventSerializer`, unknown event types rejected |
| WebSocket protocol (`core-messaging`, `domain-message`) | Separate sealed `ChatCommand` inbound records and `ChatServerEvent` outbound records, typed presence records, exhaustive destination dispatch, failures represented by `CommandRejected` |
| Notification targeting (`domain-notification`) | Sealed `ContentTarget` with exhaustive recipient resolution; `MessageTarget` rejected explicitly until chat-participant audience logic exists |
| Auth outcomes (`domain-user`) | Sealed `TokenRefreshResult` and `ActivationResult` outcome records; immutable `AuthResponse` record |
| Reactions and API DTOs (`core-shared`, `domain-reaction`, `domain-post`, `domain-comment`, `domain-notification`, `domain-message`, `domain-chat`) | Typed `ReactionType` enum with legacy lowercase wire/DB conversion, generic content URNs, typed query port, record API DTOs with preserved JSON shape and defensive list copies |
| API problems (`core-shared`, `core-web`) | Sealed `ApiProblem` variants with a consistent `timestamp/status/code/message` body, consolidated `GlobalExceptionHandler` mapper, removal of mutable `CustomErrorResponse`/`stackTrace`, legacy single-entry-map serialization for `FieldValidationError` |

JPA entities and repositories, Spring services/listeners/adapters/configuration
beans, and SQL read models remain classes as defined above.

## Related ADRs
- ADR 001: Core/Domain Split Architecture
- ADR 003: Transactional Outbox Pattern for Domain Events
- ADR 005: Feed-Visibility Read Model

## References
- `docs/architecture/events.md`
- `docs/architecture/modular-architecture-overview.md`
- `docs/rules/module-rules/01-dependency-rules.md`
- `docs/plans/dop-refactoring.md`
- `docs/plans/dop-conventions.md`

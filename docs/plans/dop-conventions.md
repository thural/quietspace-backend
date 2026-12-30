# DOP Conventions — quietspace-backend

Companion conventions for ADR 007 and `docs/plans/dop-refactoring.md`.

## 1. Record or class?

| Use | Shape |
|-----|-------|
| Immutable event, command, server event, target, result, problem, read-only DTO | `record` |
| JPA entity, embeddable lifecycle object, managed collection owner | `class` |
| Spring service, listener, adapter, configuration bean | `class` |
| Object needing framework no-arg construction for mutable binding | `class` |

Records validate invariants in compact constructors (non-null identifiers, non-blank text, consistent coordinates). Do not add mutable collections to records: defensively copy into immutable collections in the constructor.

## 2. Sealed hierarchies

- Declare the closed set explicitly: `sealed interface X permits A, B, C`.
- Prefer top-level records in the same package (required in the unnamed module).
- Switch expressions over a sealed hierarchy omit `default`:

```java
String label(Event event) {
    return switch (event) {
        case UserRegistered(var id, var email) -> "registered " + id;
        case UserDeleted(var id) -> "deleted " + id;
    };
}
```

- Use record patterns when the decision needs component values; bind type patterns only when the whole value is needed.
- Use `default` only when the input is genuinely open (external wire values, unknown event types) and document the rejection behavior.

## 3. Boundaries and wire compatibility

- Domain sealed records are not automatically wire DTOs. Serialization and transport adapters translate between the two when the wire format has fields, names, or versioning that differ from the internal model.
- Inbound decoders accept the current wire shape and any documented legacy shape, normalize once into the sealed model, and reject unknown types explicitly. Outbound encoders emit a stable type discriminator.
- Unknown domain event types at consumers must be rejected to a dead-letter/no-requeue path rather than dropped silently.
- Do not enable Jackson polymorphic default typing for sealed hierarchies.

## 4. Exhaustive decision points

- Keep I/O out of pure decision functions. Resolve identifiers/recipients with a small function that returns data; perform persistence and messaging in the caller.
- Do not reuse one hierarchy for both inbound commands and outbound server events: client-controlled fields must not be able to construct server-only variants.
- If a broad shared union forces unrelated consumers to switch over every event, define narrower family interfaces or consumer-local sealed types instead.

## 5. Tests for sealed hierarchies

- Unit tests: one happy-path case per concrete variant; parameterized tests for invalid construction and unknown wire input.
- Assert on returned value/variant and on critical external side effects only (save, publish, send), per `docs/guides/tests/unit-test-guidelines.md`.
- Serialization round-trip tests cover every variant plus at least one legacy payload shape.
- Full-context integration tests (`*IT`) cover the transport/protocol boundary where the wire shape matters (WebSocket STOMP, HTTP controller mapping).
- Exhaustiveness is enforced by the compiler, not by a test: adding a variant must fail compilation at every exhaustive switch.

## 6. Commit style

Short, descriptive, imperative, no emojis, scoped when useful:

- `refactor(core-eventing): model domain events as sealed immutable records`
- `test(domain-notification): cover legacy content URN decoding`
- `docs: update event catalog for sealed event model`

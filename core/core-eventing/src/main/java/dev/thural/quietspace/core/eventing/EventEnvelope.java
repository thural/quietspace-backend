package dev.thural.quietspace.core.eventing;

import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.UUID;

/**
 * Immutable transport and delivery metadata around a domain event payload.
 * Aggregate identity is assigned when the event is published, never mutated
 * onto the payload afterwards.
 */
public record EventEnvelope(
        UUID eventId,
        OffsetDateTime occurredAt,
        String aggregateType,
        UUID aggregateId,
        String eventType,
        DomainEvent payload
) {

    public EventEnvelope {
        Objects.requireNonNull(eventId, "eventId is required");
        Objects.requireNonNull(occurredAt, "occurredAt is required");
        Objects.requireNonNull(aggregateType, "aggregateType is required");
        Objects.requireNonNull(aggregateId, "aggregateId is required");
        Objects.requireNonNull(eventType, "eventType is required");
        Objects.requireNonNull(payload, "payload is required");
    }

    public static EventEnvelope create(String aggregateType, UUID aggregateId, DomainEvent payload) {
        return new EventEnvelope(
                UUID.randomUUID(),
                OffsetDateTime.now(),
                aggregateType,
                aggregateId,
                EventTypes.typeOf(payload),
                payload
        );
    }
}

package dev.thural.quietspace.core.eventing;

import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.io.Serializable;
import java.util.UUID;

/**
 * Composite identifier for {@link ProcessedEvent}: an event may be processed
 * once per consumer, so idempotency is scoped to {@code (eventId, consumer)}.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode
public class ProcessedEventId implements Serializable {

    private UUID eventId;
    private String consumer;
}

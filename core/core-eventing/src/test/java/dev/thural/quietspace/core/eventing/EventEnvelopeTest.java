package dev.thural.quietspace.core.eventing;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class EventEnvelopeTest {

    @Test
    void create_assignsIdTimestampAndEventType() {
        UUID userId = UUID.randomUUID();
        var payload = new UserDeletedEvent(userId);

        EventEnvelope envelope = EventEnvelope.create("User", userId, payload);

        assertThat(envelope.eventId()).isNotNull();
        assertThat(envelope.occurredAt()).isNotNull();
        assertThat(envelope.aggregateType()).isEqualTo("User");
        assertThat(envelope.aggregateId()).isEqualTo(userId);
        assertThat(envelope.eventType()).isEqualTo("UserDeleted");
        assertThat(envelope.payload()).isSameAs(payload);
    }

    @Test
    void constructor_givenMissingMetadata_throwsNullPointerException() {
        var payload = new UserDeletedEvent(UUID.randomUUID());

        assertThatThrownBy(() -> new EventEnvelope(null, null, null, null, null, payload))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("eventId");
    }
}

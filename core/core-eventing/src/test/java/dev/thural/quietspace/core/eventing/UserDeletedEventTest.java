package dev.thural.quietspace.core.eventing;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class UserDeletedEventTest {

    @Test
    void defaultConstructor_setsEventType() {
        var event = new UserDeletedEvent();
        assertThat(event.getEventType()).isEqualTo("UserDeleted");
    }

    @Test
    void fullConstructor_setsAllFields() {
        var userId = UUID.randomUUID();
        var event = new UserDeletedEvent(userId);

        assertThat(event.getEventType()).isEqualTo("UserDeleted");
        assertThat(event.getAggregateType()).isEqualTo("User");
        assertThat(event.getAggregateId()).isEqualTo(userId);
        assertThat(event.getUserId()).isEqualTo(userId);
    }

    @Test
    void serializer_roundtrip_preservesEvent() {
        var serializer = new EventSerializer();
        var original = new UserDeletedEvent(UUID.randomUUID());

        var deserialized = serializer.deserialize(serializer.serialize(original), UserDeletedEvent.class);

        assertThat(deserialized.getEventId()).isEqualTo(original.getEventId());
        assertThat(deserialized.getUserId()).isEqualTo(original.getUserId());
        assertThat(deserialized.getEventType()).isEqualTo("UserDeleted");
    }
}

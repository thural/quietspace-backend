package dev.thural.quietspace.core.eventing;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class EventSerializerTest {

    private final ObjectMapper mapper = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
    private final EventSerializer serializer = new EventSerializer(mapper);

    @Test
    void serialize_thenDeserialize_preservesEvent() {
        var original = new UserRegisteredEvent(UUID.randomUUID(), "john", "john@example.com", "123456");

        String json = serializer.serialize(original);
        var deserialized = serializer.deserialize(json, UserRegisteredEvent.class);

        assertThat(deserialized.getEventId()).isEqualTo(original.getEventId());
        assertThat(deserialized.getUsername()).isEqualTo("john");
        assertThat(deserialized.getEmail()).isEqualTo("john@example.com");
        assertThat(deserialized.getActivationCode()).isEqualTo("123456");
        assertThat(deserialized.getEventType()).isEqualTo("UserRegistered");
    }

    @Test
    void deserialize_invalidJson_throwsIllegalStateException() {
        assertThatThrownBy(() -> serializer.deserialize("not json", UserRegisteredEvent.class))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Failed to deserialize");
    }

    @Test
    void serialize_null_returnsNullString() {
        String json = serializer.serialize(null);
        assertThat(json).isEqualTo("null");
    }

    @Test
    void deserialize_withoutType_resolvesAllEventTypes() {
        UUID userId = UUID.randomUUID();
        UUID postId = UUID.randomUUID();
        UUID chatId = UUID.randomUUID();
        List<DomainEvent> events = List.of(
                new UserRegisteredEvent(userId, "john", "john@example.com", "123456"),
                new UserDeletedEvent(userId),
                new UserFollowedEvent(userId, UUID.randomUUID()),
                new UserUnfollowedEvent(userId, UUID.randomUUID()),
                new UserPrivacyChangedEvent(userId, true),
                new PostCreatedEvent(postId, userId, "title", "body"),
                new CommentCreatedEvent(UUID.randomUUID(), postId, userId, "nice"),
                new ReactionAddedEvent(UUID.randomUUID(), postId, "urn:quietspace:post", "like", userId),
                new MessageSentEvent(UUID.randomUUID(), chatId, userId, "hello")
        );

        for (DomainEvent original : events) {
            DomainEvent roundTripped = serializer.deserialize(serializer.serialize(original));

            assertThat(roundTripped).isInstanceOf(original.getClass());
            assertThat(roundTripped.getEventId()).isEqualTo(original.getEventId());
            assertThat(roundTripped.getEventType()).isEqualTo(original.getEventType());
            assertThat(roundTripped.getAggregateType()).isEqualTo(original.getAggregateType());
            assertThat(roundTripped.getAggregateId()).isEqualTo(original.getAggregateId());
        }
    }

    @Test
    void deserialize_withoutType_preservesUserPrivacyFlag() {
        var original = new UserPrivacyChangedEvent(UUID.randomUUID(), true);

        var roundTripped = (UserPrivacyChangedEvent) serializer.deserialize(serializer.serialize(original));

        assertThat(roundTripped.isPrivate()).isTrue();
    }

    @Test
    void deserialize_withoutType_givenUnknownEventType_throwsIllegalArgumentException() {
        String json = "{\"eventType\":\"UnknownEvent\"}";

        assertThatThrownBy(() -> serializer.deserialize(json))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Unknown domain event type");
    }

    @Test
    void deserialize_withoutType_givenMissingEventType_throwsIllegalArgumentException() {
        assertThatThrownBy(() -> serializer.deserialize("{}"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("missing eventType");
    }
}
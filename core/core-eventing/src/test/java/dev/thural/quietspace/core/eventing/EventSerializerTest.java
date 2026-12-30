package dev.thural.quietspace.core.eventing;

import dev.thural.quietspace.core.shared.enums.ReactionType;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class EventSerializerTest {

    private final ObjectMapper mapper = new ObjectMapper();
    private final EventSerializer serializer = new EventSerializer(mapper);

    @Test
    void serialize_thenDeserialize_preservesEnvelopeAndPayload() {
        UUID userId = UUID.randomUUID();
        var original = envelope("User", userId,
                new UserRegisteredEvent(userId, "john", "john@example.com", "123456"));

        String json = serializer.serialize(original);
        EventEnvelope deserialized = serializer.deserialize(json);

        assertThat(deserialized.eventId()).isEqualTo(original.eventId());
        assertThat(deserialized.occurredAt()).isEqualTo(original.occurredAt());
        assertThat(deserialized.aggregateType()).isEqualTo("User");
        assertThat(deserialized.aggregateId()).isEqualTo(userId);
        assertThat(deserialized.eventType()).isEqualTo("UserRegistered");
        assertThat(deserialized.payload()).isEqualTo(original.payload());
    }

    @Test
    void serialize_writesFlatLegacyCompatibleJson() {
        UUID userId = UUID.randomUUID();
        var envelope = envelope("User", userId,
                new UserRegisteredEvent(userId, "john", "john@example.com", "123456"));

        String json = serializer.serialize(envelope);

        assertThat(json).contains("\"eventType\":\"UserRegistered\"");
        assertThat(json).contains("\"aggregateType\":\"User\"");
        assertThat(json).contains("\"username\":\"john\"");
        assertThat(json).doesNotContain("\"payload\"");
    }

    @Test
    void deserialize_withoutType_resolvesAllEventTypes() {
        UUID userId = UUID.randomUUID();
        UUID postId = UUID.randomUUID();
        UUID chatId = UUID.randomUUID();
        List<EventEnvelope> envelopes = List.of(
                envelope("User", userId, new UserRegisteredEvent(userId, "john", "john@example.com", "123456")),
                envelope("User", userId, new UserDeletedEvent(userId)),
                envelope("User", userId, new UserFollowedEvent(userId, UUID.randomUUID())),
                envelope("User", userId, new UserUnfollowedEvent(userId, UUID.randomUUID())),
                envelope("User", userId, new UserPrivacyChangedEvent(userId, true)),
                envelope("Post", postId, new PostCreatedEvent(postId, userId, "title", "body")),
                envelope("Comment", UUID.randomUUID(), new CommentCreatedEvent(UUID.randomUUID(), postId, userId, "nice")),
                envelope("Reaction", UUID.randomUUID(), new ReactionAddedEvent(UUID.randomUUID(), postId,
                        "urn:quietspace:post", ReactionType.LIKE, userId)),
                envelope("Message", UUID.randomUUID(), new MessageSentEvent(UUID.randomUUID(), chatId, userId, "hello"))
        );

        for (EventEnvelope original : envelopes) {
            EventEnvelope roundTripped = serializer.deserialize(serializer.serialize(original));

            assertThat(roundTripped.eventType()).isEqualTo(original.eventType());
            assertThat(roundTripped.aggregateType()).isEqualTo(original.aggregateType());
            assertThat(roundTripped.aggregateId()).isEqualTo(original.aggregateId());
            assertThat(roundTripped.payload()).isEqualTo(original.payload());
        }
    }

    @Test
    void serialize_privacyChangedEvent_usesLegacyPrivateFieldName() {
        UUID userId = UUID.randomUUID();
        EventEnvelope envelope = envelope("User", userId, new UserPrivacyChangedEvent(userId, true));

        String json = serializer.serialize(envelope);

        assertThat(json).contains("\"private\":true");
        assertThat(json).doesNotContain("\"isPrivate\"");
    }

    @Test
    void deserialize_legacyFlatJson_preservesPrivacyFlag() {
        UUID eventId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        String json = """
                {
                  "eventId": "%s",
                  "timestamp": "2026-01-01T00:00:00Z",
                  "aggregateType": "User",
                  "aggregateId": "%s",
                  "eventType": "UserPrivacyChanged",
                  "userId": "%s",
                  "private": true
                }
                """.formatted(eventId, userId, userId);

        EventEnvelope deserialized = serializer.deserialize(json);

        assertThat(deserialized.eventId()).isEqualTo(eventId);
        assertThat(deserialized.occurredAt()).isEqualTo(OffsetDateTime.parse("2026-01-01T00:00:00Z"));
        assertThat(deserialized.payload()).isEqualTo(new UserPrivacyChangedEvent(userId, true));
    }

    @Test
    void deserialize_invalidJson_throwsIllegalStateException() {
        assertThatThrownBy(() -> serializer.deserialize("not json"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Failed to deserialize");
    }

    @Test
    void serialize_null_returnsNullString() {
        assertThat(serializer.serialize(null)).isEqualTo("null");
    }

    @Test
    void deserialize_givenUnknownEventType_throwsIllegalArgumentException() {
        String json = "{\"eventType\":\"UnknownEvent\"}";

        assertThatThrownBy(() -> serializer.deserialize(json))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Unknown domain event type");
    }

    @Test
    void deserialize_givenMissingEventType_throwsIllegalArgumentException() {
        assertThatThrownBy(() -> serializer.deserialize("{}"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("missing eventType");
    }

    private EventEnvelope envelope(String aggregateType, UUID aggregateId, DomainEvent payload) {
        return new EventEnvelope(UUID.randomUUID(), OffsetDateTime.now(), aggregateType, aggregateId,
                EventTypes.typeOf(payload), payload);
    }

    @Test
    void deserialize_givenLegacyReactionType_shouldBindEnumAndSerializeLowercase() {
        UUID reactionId = UUID.randomUUID();
        UUID contentId = UUID.randomUUID();
        UUID actorId = UUID.randomUUID();
        String json = """
                {
                  "eventId": "%s",
                  "timestamp": "2026-01-01T00:00:00Z",
                  "aggregateType": "Reaction",
                  "aggregateId": "%s",
                  "eventType": "ReactionAdded",
                  "reactionId": "%s",
                  "contentId": "%s",
                  "contentType": "urn:quietspace:post",
                  "reactionType": "like",
                  "actorId": "%s"
                }
                """.formatted(UUID.randomUUID(), reactionId, reactionId, contentId, actorId);

        EventEnvelope deserialized = serializer.deserialize(json);

        assertThat(deserialized.payload()).isEqualTo(
                new ReactionAddedEvent(reactionId, contentId, "urn:quietspace:post", ReactionType.LIKE, actorId));
        assertThat(serializer.serialize(deserialized)).contains("\"reactionType\":\"like\"");
    }
}

package dev.thural.quietspace.core.messaging;

import com.fasterxml.jackson.databind.ObjectMapper;
import dev.thural.quietspace.core.eventing.OutboxEvent;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class OutboxEventPublisherTest {

    @Mock
    private RabbitTemplate rabbitTemplate;

    private final SimpleMeterRegistry meterRegistry = new SimpleMeterRegistry();

    private OutboxEventPublisher publisher;

    @BeforeEach
    void setUp() {
        publisher = new OutboxEventPublisher(rabbitTemplate, new ObjectMapper(), meterRegistry);
    }

    @Test
    void publish_sendsStoredJsonPayloadAsRawMessage() {
        UUID id = UUID.randomUUID();
        String payload = "{\"eventId\":\"abc\",\"eventType\":\"UserRegistered\"}";
        var outboxEvent = OutboxEvent.builder()
                .id(id)
                .aggregateType("User")
                .aggregateId(UUID.randomUUID())
                .eventType("UserRegistered")
                .payload(payload)
                .createdAt(OffsetDateTime.now())
                .build();

        publisher.publish(outboxEvent);

        var messageCaptor = ArgumentCaptor.forClass(Message.class);
        verify(rabbitTemplate).send(eq("domain.events"), eq("domain.user.registered"), messageCaptor.capture());
        Message message = messageCaptor.getValue();
        assertThat(StandardCharsets.UTF_8.decode(ByteBuffer.wrap(message.getBody())).toString()).isEqualTo(payload);
        assertThat(message.getMessageProperties().getContentType()).isEqualTo(MessageProperties.CONTENT_TYPE_JSON);
        assertThat(message.getMessageProperties().getMessageId()).isEqualTo(id.toString());
    }

    @Test
    void publish_unwrapsJsonStringEncodedPayload() {
        UUID id = UUID.randomUUID();
        String payload = "{\"eventId\":\"abc\",\"eventType\":\"UserRegistered\"}";
        var outboxEvent = OutboxEvent.builder()
                .id(id)
                .aggregateType("User")
                .aggregateId(UUID.randomUUID())
                .eventType("UserRegistered")
                .payload("\"" + payload.replace("\"", "\\\"") + "\"")
                .createdAt(OffsetDateTime.now())
                .build();

        publisher.publish(outboxEvent);

        var messageCaptor = ArgumentCaptor.forClass(Message.class);
        verify(rabbitTemplate).send(eq("domain.events"), eq("domain.user.registered"), messageCaptor.capture());
        Message message = messageCaptor.getValue();
        assertThat(StandardCharsets.UTF_8.decode(ByteBuffer.wrap(message.getBody())).toString()).isEqualTo(payload);
    }

    @Test
    void publish_incrementsOutboxEventsCounterTaggedByEventType() {
        publisher.publish(event("User", "UserRegistered"));
        publisher.publish(event("User", "UserRegistered"));
        publisher.publish(event("Post", "PostCreated"));

        assertThat(meterRegistry.get(OutboxEventPublisher.OUTBOX_EVENTS_METRIC)
                .tag("eventType", "UserRegistered")
                .counter()
                .count()).isEqualTo(2.0);
        assertThat(meterRegistry.get(OutboxEventPublisher.OUTBOX_EVENTS_METRIC)
                .tag("eventType", "PostCreated")
                .counter()
                .count()).isEqualTo(1.0);
    }

    @Test
    void publish_rejectsEventWithoutId() {
        var outboxEvent = OutboxEvent.builder()
                .aggregateType("User")
                .aggregateId(UUID.randomUUID())
                .eventType("UserRegistered")
                .payload("{}")
                .createdAt(OffsetDateTime.now())
                .build();

        assertThatThrownBy(() -> publisher.publish(outboxEvent))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("Outbox event id is required before publishing");
        verifyNoInteractions(rabbitTemplate);
        assertThat(meterRegistry.find(OutboxEventPublisher.OUTBOX_EVENTS_METRIC).counter()).isNull();
    }

    @Test
    void routingKey_followsDocumentedConvention() {
        assertThat(OutboxEventPublisher.routingKey(event("User", "UserRegistered")))
                .isEqualTo("domain.user.registered");
        assertThat(OutboxEventPublisher.routingKey(event("User", "UserDeleted")))
                .isEqualTo("domain.user.deleted");
        assertThat(OutboxEventPublisher.routingKey(event("User", "UserFollowed")))
                .isEqualTo("domain.user.followed");
        assertThat(OutboxEventPublisher.routingKey(event("User", "UserUnfollowed")))
                .isEqualTo("domain.user.unfollowed");
        assertThat(OutboxEventPublisher.routingKey(event("User", "UserPrivacyChanged")))
                .isEqualTo("domain.user.privacy-changed");
        assertThat(OutboxEventPublisher.routingKey(event("Post", "PostCreated")))
                .isEqualTo("domain.post.created");
        assertThat(OutboxEventPublisher.routingKey(event("Comment", "CommentCreated")))
                .isEqualTo("domain.comment.created");
        assertThat(OutboxEventPublisher.routingKey(event("Reaction", "ReactionAdded")))
                .isEqualTo("domain.reaction.added");
        assertThat(OutboxEventPublisher.routingKey(event("Message", "MessageSent")))
                .isEqualTo("domain.message.sent");
    }

    private OutboxEvent event(String aggregateType, String eventType) {
        return OutboxEvent.builder()
                .id(UUID.randomUUID())
                .aggregateType(aggregateType)
                .eventType(eventType)
                .payload("{}")
                .createdAt(OffsetDateTime.now())
                .build();
    }
}

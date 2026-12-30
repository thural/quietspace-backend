package dev.thural.quietspace.core.messaging;

import dev.thural.quietspace.core.eventing.EventEnvelope;
import dev.thural.quietspace.core.eventing.EventSerializer;
import dev.thural.quietspace.core.eventing.UserRegisteredEvent;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;
import org.springframework.context.ApplicationEventPublisher;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DomainEventConsumerTest {

    @Mock
    private EventSerializer eventSerializer;

    @Mock
    private ApplicationEventPublisher applicationEventPublisher;

    @InjectMocks
    private DomainEventConsumer consumer;

    @Test
    void handleDomainEvent_deserializesAndDispatchesEnvelope() {
        String payload = "{\"eventType\":\"UserRegistered\"}";
        UUID userId = UUID.randomUUID();
        var envelope = EventEnvelope.create("User", userId,
                new UserRegisteredEvent(userId, "john", "john@example.com", "123456"));
        when(eventSerializer.deserialize(payload)).thenReturn(envelope);

        consumer.handleDomainEvent(message(payload));

        verify(applicationEventPublisher).publishEvent(envelope);
    }

    @Test
    void handleDomainEvent_givenMalformedPayload_rejectsWithoutRequeue() {
        String payload = "not json";
        when(eventSerializer.deserialize(payload)).thenThrow(new IllegalStateException("Failed to deserialize"));

        assertThatThrownBy(() -> consumer.handleDomainEvent(message(payload)))
                .isInstanceOf(AmqpRejectAndDontRequeueException.class);

        verifyNoInteractions(applicationEventPublisher);
    }

    @Test
    void handleDomainEvent_givenUnknownEventType_rejectsWithoutRequeue() {
        String payload = "{\"eventType\":\"UnknownEvent\"}";
        when(eventSerializer.deserialize(payload)).thenThrow(new IllegalArgumentException("Unknown domain event type"));

        assertThatThrownBy(() -> consumer.handleDomainEvent(message(payload)))
                .isInstanceOf(AmqpRejectAndDontRequeueException.class);

        verifyNoInteractions(applicationEventPublisher);
    }

    private Message message(String payload) {
        return new Message(payload.getBytes(StandardCharsets.UTF_8));
    }
}

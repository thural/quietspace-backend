package dev.thural.quietspace.core.eventing;

import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TransactionalEventPublisherTest {

    @Mock
    private OutboxEventRepository outboxEventRepository;

    @Mock
    private EventSerializer eventSerializer;

    @Mock
    private EntityManager entityManager;

    @InjectMocks
    private TransactionalEventPublisher publisher;

    @Test
    void publish_savesEnvelopeToOutboxAndFlushes() {
        ReflectionTestUtils.setField(publisher, "entityManager", entityManager);
        UUID userId = UUID.randomUUID();
        var payload = new UserRegisteredEvent(userId, "user", "u@x.com", "123456");
        when(eventSerializer.serialize(any(EventEnvelope.class))).thenReturn("{\"eventType\":\"UserRegistered\"}");

        publisher.publish("User", userId, payload);

        var envelopeCaptor = ArgumentCaptor.forClass(EventEnvelope.class);
        verify(eventSerializer).serialize(envelopeCaptor.capture());
        EventEnvelope serializedEnvelope = envelopeCaptor.getValue();
        assertThat(serializedEnvelope.eventId()).isNotNull();
        assertThat(serializedEnvelope.occurredAt()).isNotNull();
        assertThat(serializedEnvelope.aggregateType()).isEqualTo("User");
        assertThat(serializedEnvelope.aggregateId()).isEqualTo(userId);
        assertThat(serializedEnvelope.eventType()).isEqualTo("UserRegistered");
        assertThat(serializedEnvelope.payload()).isEqualTo(payload);

        var outboxCaptor = ArgumentCaptor.forClass(OutboxEvent.class);
        verify(outboxEventRepository).save(outboxCaptor.capture());
        OutboxEvent saved = outboxCaptor.getValue();
        assertThat(saved.getAggregateType()).isEqualTo("User");
        assertThat(saved.getAggregateId()).isEqualTo(userId);
        assertThat(saved.getEventType()).isEqualTo("UserRegistered");
        assertThat(saved.getPayload()).isEqualTo("{\"eventType\":\"UserRegistered\"}");
        verify(entityManager).flush();
    }
}

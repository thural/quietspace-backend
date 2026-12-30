package dev.thural.quietspace.core.eventing;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.UUID;

@Slf4j
@Component
@RequiredArgsConstructor
public class TransactionalEventPublisher {

    private final OutboxEventRepository outboxEventRepository;
    private final EventSerializer eventSerializer;

    @PersistenceContext
    private EntityManager entityManager;

    @Transactional
    public void publish(String aggregateType, UUID aggregateId, DomainEvent payload) {
        EventEnvelope envelope = EventEnvelope.create(aggregateType, aggregateId, payload);
        OutboxEvent outboxEvent = OutboxEvent.builder()
                .aggregateType(envelope.aggregateType())
                .aggregateId(envelope.aggregateId())
                .eventType(envelope.eventType())
                .payload(eventSerializer.serialize(envelope))
                .createdAt(OffsetDateTime.now())
                .build();

        outboxEventRepository.save(outboxEvent);
        entityManager.flush();

        log.debug("Published domain event {} with aggregateId {} to outbox", envelope.eventType(), envelope.aggregateId());
    }
}

package dev.thural.quietspace.core.messaging;

import dev.thural.quietspace.core.eventing.DomainEvent;
import dev.thural.quietspace.core.eventing.EventSerializer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;

/**
 * Consumes domain events from {@code domain.events.queue}, deserializes the
 * stored JSON payload back into its event type, and dispatches it to the
 * application's {@code @EventListener} beans.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DomainEventConsumer {

    private final EventSerializer eventSerializer;
    private final ApplicationEventPublisher applicationEventPublisher;

    @RabbitListener(queues = RabbitMQConfig.DOMAIN_EVENTS_QUEUE)
    public void handleDomainEvent(Message message) {
        String payload = StandardCharsets.UTF_8.decode(ByteBuffer.wrap(message.getBody())).toString();
        DomainEvent event;
        try {
            event = eventSerializer.deserialize(payload);
        } catch (RuntimeException e) {
            log.error("Rejecting malformed domain event message: {}", e.getMessage(), e);
            throw new AmqpRejectAndDontRequeueException("Malformed domain event payload", e);
        }

        applicationEventPublisher.publishEvent(event);
        log.debug("Dispatched domain event {} ({})", event.getEventType(), event.getEventId());
    }
}

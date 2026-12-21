package dev.thural.quietspace.core.messaging;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.thural.quietspace.core.eventing.OutboxEvent;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Objects;

/**
 * Publishes persisted outbox rows to the {@code domain.events} topic exchange.
 *
 * <p>The stored JSON payload is sent as-is as a raw AMQP message so that the
 * configured {@code JacksonJsonMessageConverter} does not encode it a second
 * time.</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OutboxEventPublisher {

    static final String OUTBOX_EVENTS_METRIC = "quietspace.outbox.events";

    private final RabbitTemplate rabbitTemplate;
    private final ObjectMapper objectMapper;
    private final MeterRegistry meterRegistry;

    public void publish(OutboxEvent outboxEvent) {
        String routingKey = routingKey(outboxEvent);
        String messageId = Objects.requireNonNull(outboxEvent.getId(),
                "Outbox event id is required before publishing").toString();
        String payload = normalizePayload(outboxEvent.getPayload());
        Message message = MessageBuilder
                .withBody(payload.getBytes(StandardCharsets.UTF_8))
                .setContentType(MessageProperties.CONTENT_TYPE_JSON)
                .setContentEncoding(StandardCharsets.UTF_8.name())
                .setMessageId(messageId)
                .build();

        rabbitTemplate.send(RabbitMQConfig.DOMAIN_EVENTS_EXCHANGE, routingKey, message);
        Counter.builder(OUTBOX_EVENTS_METRIC)
                .description("Domain events published from the transactional outbox")
                .tag("eventType", outboxEvent.getEventType())
                .register(meterRegistry)
                .increment();
        log.debug("Published outbox event {} to exchange {} with routing key {}",
                outboxEvent.getId(), RabbitMQConfig.DOMAIN_EVENTS_EXCHANGE, routingKey);
    }

    /**
     * Some JSON column implementations (notably H2 in MySQL mode) return a
     * string column value as a JSON string literal, so the stored JSON object
     * arrives wrapped in quotes and escaped. Unwrap it before publishing so
     * consumers always receive the JSON object itself.
     */
    private String normalizePayload(String payload) {
        try {
            JsonNode root = objectMapper.readTree(payload);
            if (root != null && root.isTextual()) {
                return root.asText();
            }
        } catch (JsonProcessingException e) {
            log.warn("Outbox event payload is not valid JSON; publishing as-is", e);
        }
        return payload;
    }

    static String routingKey(OutboxEvent outboxEvent) {
        String aggregateType = outboxEvent.getAggregateType();
        String aggregate = aggregateType.toLowerCase(Locale.ROOT);
        String action = outboxEvent.getEventType();
        if (action.startsWith(aggregateType) && action.length() > aggregateType.length()) {
            action = action.substring(aggregateType.length());
        }
        String kebabAction = action
                .replaceAll("([a-z0-9])([A-Z])", "$1-$2")
                .toLowerCase(Locale.ROOT);
        return "domain." + aggregate + "." + kebabAction;
    }
}

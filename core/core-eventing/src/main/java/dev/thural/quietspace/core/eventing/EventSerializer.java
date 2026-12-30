package dev.thural.quietspace.core.eventing;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Serializes {@link EventEnvelope} instances in the flat JSON shape already
 * stored by the outbox and published to RabbitMQ: envelope metadata and payload
 * fields share one top-level object. Envelope metadata is stripped before the
 * payload record is decoded.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class EventSerializer {

    private final ObjectMapper objectMapper;

    public EventSerializer() {
        this.objectMapper = new ObjectMapper();
    }

    public String serialize(EventEnvelope envelope) {
        if (envelope == null) {
            return "null";
        }
        try {
            ObjectNode root = objectMapper.createObjectNode();
            root.set("eventId", objectMapper.valueToTree(envelope.eventId()));
            root.set("timestamp", objectMapper.valueToTree(envelope.occurredAt()));
            root.put("aggregateType", envelope.aggregateType());
            root.set("aggregateId", objectMapper.valueToTree(envelope.aggregateId()));
            root.put("eventType", envelope.eventType());
            ObjectNode payloadNode = objectMapper.valueToTree(envelope.payload());
            root.setAll(payloadNode);
            return objectMapper.writeValueAsString(root);
        } catch (JacksonException e) {
            log.error("Failed to serialize domain event: {}", envelope.eventType(), e);
            throw new IllegalStateException("Failed to serialize domain event", e);
        }
    }

    public EventEnvelope deserialize(String payload) {
        try {
            JsonNode root = objectMapper.readTree(payload);
            if (root == null || !root.isObject()) {
                throw new IllegalArgumentException("Domain event payload must be a JSON object");
            }
            JsonNode typeNode = root.get("eventType");
            if (typeNode == null || typeNode.isNull() || typeNode.asString().isBlank()) {
                throw new IllegalArgumentException("Domain event payload is missing eventType");
            }
            String eventType = typeNode.asString();
            DomainEvent event = decodePayload((ObjectNode) root, eventType);
            return new EventEnvelope(
                    requireUuid(root, "eventId"),
                    requireTimestamp(root, "timestamp"),
                    requireText(root, "aggregateType"),
                    requireUuid(root, "aggregateId"),
                    eventType,
                    event
            );
        } catch (JacksonException e) {
            log.error("Failed to deserialize domain event payload", e);
            throw new IllegalStateException("Failed to deserialize domain event", e);
        }
    }

    private DomainEvent decodePayload(ObjectNode root, String eventType) throws JacksonException {
        ObjectNode payloadNode = (ObjectNode) root.deepCopy();
        payloadNode.remove("eventId");
        payloadNode.remove("timestamp");
        payloadNode.remove("aggregateType");
        payloadNode.remove("aggregateId");
        payloadNode.remove("eventType");
        return switch (eventType) {
            case "UserRegistered" -> objectMapper.treeToValue(payloadNode, UserRegisteredEvent.class);
            case "UserDeleted" -> objectMapper.treeToValue(payloadNode, UserDeletedEvent.class);
            case "UserFollowed" -> objectMapper.treeToValue(payloadNode, UserFollowedEvent.class);
            case "UserUnfollowed" -> objectMapper.treeToValue(payloadNode, UserUnfollowedEvent.class);
            case "UserPrivacyChanged" -> objectMapper.treeToValue(payloadNode, UserPrivacyChangedEvent.class);
            case "PostCreated" -> objectMapper.treeToValue(payloadNode, PostCreatedEvent.class);
            case "CommentCreated" -> objectMapper.treeToValue(payloadNode, CommentCreatedEvent.class);
            case "MessageSent" -> objectMapper.treeToValue(payloadNode, MessageSentEvent.class);
            case "ReactionAdded" -> objectMapper.treeToValue(payloadNode, ReactionAddedEvent.class);
            default -> throw new IllegalArgumentException("Unknown domain event type: " + eventType);
        };
    }

    private UUID requireUuid(JsonNode root, String field) {
        JsonNode node = root.get(field);
        if (node == null || node.isNull() || node.asString().isBlank()) {
            throw new IllegalArgumentException("Domain event payload is missing " + field);
        }
        return UUID.fromString(node.asString());
    }

    private String requireText(JsonNode root, String field) {
        JsonNode node = root.get(field);
        if (node == null || node.isNull() || node.asString().isBlank()) {
            throw new IllegalArgumentException("Domain event payload is missing " + field);
        }
        return node.asString();
    }

    private OffsetDateTime requireTimestamp(JsonNode root, String field) throws JacksonException {
        JsonNode node = root.get(field);
        if (node == null || node.isNull()) {
            throw new IllegalArgumentException("Domain event payload is missing " + field);
        }
        return objectMapper.treeToValue(node, OffsetDateTime.class);
    }
}

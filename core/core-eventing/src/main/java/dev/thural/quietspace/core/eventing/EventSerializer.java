package dev.thural.quietspace.core.eventing;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Map;

@Slf4j
@Component
@RequiredArgsConstructor
public class EventSerializer {

    private static final Map<String, Class<? extends DomainEvent>> EVENT_TYPES = Map.ofEntries(
            Map.entry("UserRegistered", UserRegisteredEvent.class),
            Map.entry("UserDeleted", UserDeletedEvent.class),
            Map.entry("UserFollowed", UserFollowedEvent.class),
            Map.entry("UserUnfollowed", UserUnfollowedEvent.class),
            Map.entry("UserPrivacyChanged", UserPrivacyChangedEvent.class),
            Map.entry("PostCreated", PostCreatedEvent.class),
            Map.entry("CommentCreated", CommentCreatedEvent.class),
            Map.entry("ReactionAdded", ReactionAddedEvent.class),
            Map.entry("MessageSent", MessageSentEvent.class)
    );

    private final ObjectMapper objectMapper;

    public EventSerializer() {
        this.objectMapper = new ObjectMapper()
                .registerModule(new JavaTimeModule())
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
    }

    public String serialize(DomainEvent event) {
        try {
            return objectMapper.writeValueAsString(event);
        } catch (JsonProcessingException e) {
            log.error("Failed to serialize domain event: {}", event.getClass().getSimpleName(), e);
            throw new IllegalStateException("Failed to serialize domain event", e);
        }
    }

    public <T extends DomainEvent> T deserialize(String payload, Class<T> eventType) {
        try {
            return objectMapper.readValue(payload, eventType);
        } catch (JsonProcessingException e) {
            log.error("Failed to deserialize domain event payload to {}", eventType.getSimpleName(), e);
            throw new IllegalStateException("Failed to deserialize domain event", e);
        }
    }

    public DomainEvent deserialize(String payload) {
        try {
            JsonNode root = objectMapper.readTree(payload);
            JsonNode eventTypeNode = root == null ? null : root.get("eventType");
            if (eventTypeNode == null || eventTypeNode.isNull() || eventTypeNode.asText().isBlank()) {
                throw new IllegalArgumentException("Domain event payload is missing eventType");
            }
            String eventType = eventTypeNode.asText();
            Class<? extends DomainEvent> eventClass = EVENT_TYPES.get(eventType);
            if (eventClass == null) {
                throw new IllegalArgumentException("Unknown domain event type: " + eventType);
            }
            return objectMapper.treeToValue(root, eventClass);
        } catch (JsonProcessingException e) {
            log.error("Failed to deserialize domain event payload", e);
            throw new IllegalStateException("Failed to deserialize domain event", e);
        }
    }
}
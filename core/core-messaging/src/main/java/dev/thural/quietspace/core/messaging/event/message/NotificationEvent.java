package dev.thural.quietspace.core.messaging.event.message;

import com.fasterxml.jackson.annotation.JsonInclude;
import dev.thural.quietspace.core.messaging.event.EventType;

import java.util.Objects;
import java.util.UUID;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record NotificationEvent(
        UUID notificationId,
        UUID actorId,
        UUID recipientId,
        EventType type
) {

    public NotificationEvent {
        Objects.requireNonNull(notificationId, "notificationId must not be null");
        Objects.requireNonNull(actorId, "actorId must not be null");
        Objects.requireNonNull(recipientId, "recipientId must not be null");
        Objects.requireNonNull(type, "type must not be null");
    }
}

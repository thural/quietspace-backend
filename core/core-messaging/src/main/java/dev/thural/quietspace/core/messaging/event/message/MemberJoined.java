package dev.thural.quietspace.core.messaging.event.message;

import java.util.Objects;
import java.util.UUID;

public record MemberJoined(UUID chatId, UUID actorId, UUID recipientId, String message) implements ChatServerEvent {

    public MemberJoined {
        Objects.requireNonNull(chatId, "chatId must not be null");
        Objects.requireNonNull(actorId, "actorId must not be null");
        Objects.requireNonNull(recipientId, "recipientId must not be null");
        if (message == null || message.isBlank()) {
            throw new IllegalArgumentException("message must not be blank");
        }
    }

    @Override
    public String type() {
        return "JOINED_CHAT";
    }
}

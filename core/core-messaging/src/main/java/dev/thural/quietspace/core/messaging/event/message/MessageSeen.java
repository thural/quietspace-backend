package dev.thural.quietspace.core.messaging.event.message;

import java.util.Objects;
import java.util.UUID;

public record MessageSeen(UUID chatId, UUID messageId) implements ChatServerEvent {

    public MessageSeen {
        Objects.requireNonNull(chatId, "chatId must not be null");
        Objects.requireNonNull(messageId, "messageId must not be null");
    }

    @Override
    public String type() {
        return "SEEN_MESSAGE";
    }
}

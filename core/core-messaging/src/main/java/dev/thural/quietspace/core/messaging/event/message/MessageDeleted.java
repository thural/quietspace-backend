package dev.thural.quietspace.core.messaging.event.message;

import java.util.Objects;
import java.util.UUID;

public record MessageDeleted(UUID chatId, UUID actorId, UUID messageId) implements ChatServerEvent {

    public MessageDeleted {
        Objects.requireNonNull(chatId, "chatId must not be null");
        Objects.requireNonNull(actorId, "actorId must not be null");
        Objects.requireNonNull(messageId, "messageId must not be null");
    }

    @Override
    public String type() {
        return "DELETE_MESSAGE";
    }
}

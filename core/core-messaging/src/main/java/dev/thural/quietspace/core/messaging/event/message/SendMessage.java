package dev.thural.quietspace.core.messaging.event.message;

import java.util.Objects;
import java.util.UUID;

public record SendMessage(UUID chatId, UUID recipientId, String text) implements ChatCommand {

    public SendMessage {
        Objects.requireNonNull(chatId, "chatId must not be null");
        Objects.requireNonNull(recipientId, "recipientId must not be null");
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException("text must not be blank");
        }
    }
}

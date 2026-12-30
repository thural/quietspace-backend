package dev.thural.quietspace.core.eventing;

import java.util.Objects;
import java.util.UUID;

public record MessageSentEvent(
        UUID messageId,
        UUID chatId,
        UUID senderId,
        String text
) implements DomainEvent {

    public MessageSentEvent {
        Objects.requireNonNull(messageId, "messageId is required");
        Objects.requireNonNull(chatId, "chatId is required");
        Objects.requireNonNull(senderId, "senderId is required");
    }
}

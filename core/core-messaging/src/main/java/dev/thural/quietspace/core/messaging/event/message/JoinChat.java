package dev.thural.quietspace.core.messaging.event.message;

import java.util.Objects;
import java.util.UUID;

/**
 * Requests adding {@code recipientId} to the chat. The acting user is derived
 * from the STOMP principal.
 */
public record JoinChat(UUID chatId, UUID recipientId) implements ChatCommand {

    public JoinChat {
        Objects.requireNonNull(chatId, "chatId must not be null");
        Objects.requireNonNull(recipientId, "recipientId must not be null");
    }
}

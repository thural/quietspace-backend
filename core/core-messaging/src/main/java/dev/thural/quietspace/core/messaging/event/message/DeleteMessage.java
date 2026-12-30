package dev.thural.quietspace.core.messaging.event.message;

import java.util.Objects;
import java.util.UUID;

public record DeleteMessage(UUID messageId) implements ChatCommand {

    public DeleteMessage {
        Objects.requireNonNull(messageId, "messageId must not be null");
    }
}

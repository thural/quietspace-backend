package dev.thural.quietspace.core.messaging.event.message;

import java.util.Objects;
import java.util.UUID;

public record MarkMessageSeen(UUID messageId) implements ChatCommand {

    public MarkMessageSeen {
        Objects.requireNonNull(messageId, "messageId must not be null");
    }
}

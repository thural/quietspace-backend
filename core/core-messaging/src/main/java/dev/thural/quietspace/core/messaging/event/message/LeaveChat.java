package dev.thural.quietspace.core.messaging.event.message;

import java.util.Objects;
import java.util.UUID;

public record LeaveChat(UUID chatId) implements ChatCommand {

    public LeaveChat {
        Objects.requireNonNull(chatId, "chatId must not be null");
    }
}

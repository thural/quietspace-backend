package dev.thural.quietspace.core.messaging.event.message;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.Objects;
import java.util.UUID;

public record TypingChanged(
        UUID chatId,
        UUID actorId,
        @JsonProperty("isTyping") Boolean isTyping
) implements ChatServerEvent {

    public TypingChanged {
        Objects.requireNonNull(chatId, "chatId must not be null");
        Objects.requireNonNull(actorId, "actorId must not be null");
        Objects.requireNonNull(isTyping, "isTyping must not be null");
    }

    @Override
    public String type() {
        return "TYPING_CHANGED";
    }
}

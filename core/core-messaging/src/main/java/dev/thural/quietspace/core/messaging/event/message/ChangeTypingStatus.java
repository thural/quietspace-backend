package dev.thural.quietspace.core.messaging.event.message;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.Objects;
import java.util.UUID;

public record ChangeTypingStatus(UUID chatId, @JsonProperty("isTyping") Boolean isTyping) implements ChatCommand {

    public ChangeTypingStatus {
        Objects.requireNonNull(chatId, "chatId must not be null");
        Objects.requireNonNull(isTyping, "isTyping must not be null");
    }
}

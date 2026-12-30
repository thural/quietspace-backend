package dev.thural.quietspace.core.messaging.event.message;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import org.jspecify.annotations.Nullable;

import java.util.Objects;
import java.util.UUID;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record MessagePosted(
        @Nullable UUID id,
        UUID chatId,
        UUID senderId,
        UUID recipientId,
        String text,
        @JsonProperty("isSeen") Boolean isSeen,
        @Nullable String senderName
) implements ChatServerEvent {

    public MessagePosted {
        Objects.requireNonNull(chatId, "chatId must not be null");
        Objects.requireNonNull(senderId, "senderId must not be null");
        Objects.requireNonNull(recipientId, "recipientId must not be null");
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException("text must not be blank");
        }
        Objects.requireNonNull(isSeen, "isSeen must not be null");
    }

    @Override
    public String type() {
        return "MESSAGE_POSTED";
    }
}

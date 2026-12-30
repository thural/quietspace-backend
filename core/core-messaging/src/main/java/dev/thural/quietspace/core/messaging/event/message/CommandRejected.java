package dev.thural.quietspace.core.messaging.event.message;

import com.fasterxml.jackson.annotation.JsonInclude;
import org.jspecify.annotations.Nullable;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record CommandRejected(String reason, @Nullable ChatCommand originalPayload) implements ChatServerEvent {

    public CommandRejected {
        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("reason must not be blank");
        }
    }

    public CommandRejected(String reason) {
        this(reason, null);
    }

    @Override
    public String type() {
        return "EXCEPTION";
    }
}

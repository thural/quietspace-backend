package dev.thural.quietspace.core.eventing;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.Objects;
import java.util.UUID;

public record UserPrivacyChangedEvent(
        UUID userId,
        @JsonProperty("private") boolean isPrivate
) implements DomainEvent {

    public UserPrivacyChangedEvent {
        Objects.requireNonNull(userId, "userId is required");
    }
}

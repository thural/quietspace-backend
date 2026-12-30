package dev.thural.quietspace.core.eventing;

import java.util.Objects;
import java.util.UUID;

public record UserDeletedEvent(UUID userId) implements DomainEvent {

    public UserDeletedEvent {
        Objects.requireNonNull(userId, "userId is required");
    }
}

package dev.thural.quietspace.core.eventing;

import java.util.Objects;
import java.util.UUID;

public record UserRegisteredEvent(
        UUID userId,
        String username,
        String email,
        String activationCode
) implements DomainEvent {

    public UserRegisteredEvent {
        Objects.requireNonNull(userId, "userId is required");
    }
}

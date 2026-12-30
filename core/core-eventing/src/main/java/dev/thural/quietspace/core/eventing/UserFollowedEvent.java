package dev.thural.quietspace.core.eventing;

import java.util.Objects;
import java.util.UUID;

public record UserFollowedEvent(UUID followerId, UUID followedId) implements DomainEvent {

    public UserFollowedEvent {
        Objects.requireNonNull(followerId, "followerId is required");
        Objects.requireNonNull(followedId, "followedId is required");
    }
}

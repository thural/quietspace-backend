package dev.thural.quietspace.core.eventing;

import dev.thural.quietspace.core.shared.enums.ReactionType;

import java.util.Objects;
import java.util.UUID;

public record ReactionAddedEvent(
        UUID reactionId,
        UUID contentId,
        String contentType,
        ReactionType reactionType,
        UUID actorId
) implements DomainEvent {

    public ReactionAddedEvent {
        Objects.requireNonNull(reactionId, "reactionId is required");
        Objects.requireNonNull(contentId, "contentId is required");
        Objects.requireNonNull(actorId, "actorId is required");
        Objects.requireNonNull(reactionType, "reactionType is required");
    }
}

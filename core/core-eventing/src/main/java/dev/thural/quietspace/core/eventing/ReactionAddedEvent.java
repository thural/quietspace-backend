package dev.thural.quietspace.core.eventing;

import java.util.Objects;
import java.util.UUID;

public record ReactionAddedEvent(
        UUID reactionId,
        UUID contentId,
        String contentType,
        String reactionType,
        UUID actorId
) implements DomainEvent {

    public ReactionAddedEvent {
        Objects.requireNonNull(reactionId, "reactionId is required");
        Objects.requireNonNull(contentId, "contentId is required");
        Objects.requireNonNull(actorId, "actorId is required");
    }
}

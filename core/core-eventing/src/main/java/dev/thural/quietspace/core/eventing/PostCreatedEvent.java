package dev.thural.quietspace.core.eventing;

import java.util.Objects;
import java.util.UUID;

public record PostCreatedEvent(
        UUID postId,
        UUID authorId,
        String title,
        String text
) implements DomainEvent {

    public PostCreatedEvent {
        Objects.requireNonNull(postId, "postId is required");
        Objects.requireNonNull(authorId, "authorId is required");
    }
}

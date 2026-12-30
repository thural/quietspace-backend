package dev.thural.quietspace.core.eventing;

import java.util.Objects;
import java.util.UUID;

public record CommentCreatedEvent(
        UUID commentId,
        UUID postId,
        UUID authorId,
        String text
) implements DomainEvent {

    public CommentCreatedEvent {
        Objects.requireNonNull(commentId, "commentId is required");
        Objects.requireNonNull(postId, "postId is required");
        Objects.requireNonNull(authorId, "authorId is required");
    }
}

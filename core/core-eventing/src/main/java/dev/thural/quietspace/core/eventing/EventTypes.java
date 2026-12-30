package dev.thural.quietspace.core.eventing;

final class EventTypes {

    private EventTypes() {
    }

    static String typeOf(DomainEvent event) {
        return switch (event) {
            case UserRegisteredEvent ignored -> "UserRegistered";
            case UserDeletedEvent ignored -> "UserDeleted";
            case UserFollowedEvent ignored -> "UserFollowed";
            case UserUnfollowedEvent ignored -> "UserUnfollowed";
            case UserPrivacyChangedEvent ignored -> "UserPrivacyChanged";
            case PostCreatedEvent ignored -> "PostCreated";
            case CommentCreatedEvent ignored -> "CommentCreated";
            case MessageSentEvent ignored -> "MessageSent";
            case ReactionAddedEvent ignored -> "ReactionAdded";
        };
    }
}

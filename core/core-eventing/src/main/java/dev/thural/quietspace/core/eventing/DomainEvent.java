package dev.thural.quietspace.core.eventing;

/**
 * Closed set of immutable domain event payloads. Envelope metadata such as
 * event id, timestamp and aggregate identity is carried by {@link EventEnvelope}.
 */
public sealed interface DomainEvent
        permits UserRegisteredEvent,
                UserDeletedEvent,
                UserFollowedEvent,
                UserUnfollowedEvent,
                UserPrivacyChangedEvent,
                PostCreatedEvent,
                CommentCreatedEvent,
                MessageSentEvent,
                ReactionAddedEvent {
}

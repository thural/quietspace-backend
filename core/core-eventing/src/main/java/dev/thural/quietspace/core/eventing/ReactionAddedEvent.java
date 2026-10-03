package dev.thural.quietspace.core.eventing;

import lombok.Getter;
import lombok.Setter;

import java.util.UUID;

@Getter
@Setter
public class ReactionAddedEvent extends DomainEvent {

    private UUID contentId;
    private String contentType;
    private String reactionType;
    private UUID actorId;

    public ReactionAddedEvent() {
        setEventType("ReactionAdded");
    }

    public ReactionAddedEvent(UUID reactionId, UUID contentId, String contentType, String reactionType, UUID actorId) {
        this();
        setAggregateType("Reaction");
        setAggregateId(reactionId);
        this.contentId = contentId;
        this.contentType = contentType;
        this.reactionType = reactionType;
        this.actorId = actorId;
    }
}
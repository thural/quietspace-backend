package dev.thural.quietspace.core.eventing;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class ReactionAddedEventTest {

    @Test
    void defaultConstructor_setsEventType() {
        var event = new ReactionAddedEvent();
        assertThat(event.getEventType()).isEqualTo("ReactionAdded");
    }

    @Test
    void fullConstructor_setsAllFields() {
        var reactionId = UUID.randomUUID();
        var contentId = UUID.randomUUID();
        var actorId = UUID.randomUUID();
        var event = new ReactionAddedEvent(reactionId, contentId,
                "urn:quietspace:post", "like", actorId);

        assertThat(event.getEventType()).isEqualTo("ReactionAdded");
        assertThat(event.getAggregateType()).isEqualTo("Reaction");
        assertThat(event.getAggregateId()).isEqualTo(reactionId);
        assertThat(event.getContentId()).isEqualTo(contentId);
        assertThat(event.getContentType()).isEqualTo("urn:quietspace:post");
        assertThat(event.getReactionType()).isEqualTo("like");
        assertThat(event.getActorId()).isEqualTo(actorId);
    }
}
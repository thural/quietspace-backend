package dev.thural.quietspace.core.eventing;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class ReactionAddedEventTest {

    @Test
    void record_exposesReactionFields() {
        var reactionId = UUID.randomUUID();
        var contentId = UUID.randomUUID();
        var actorId = UUID.randomUUID();
        var event = new ReactionAddedEvent(reactionId, contentId, "urn:quietspace:post", "like", actorId);

        assertThat(event.reactionId()).isEqualTo(reactionId);
        assertThat(event.contentId()).isEqualTo(contentId);
        assertThat(event.contentType()).isEqualTo("urn:quietspace:post");
        assertThat(event.reactionType()).isEqualTo("like");
        assertThat(event.actorId()).isEqualTo(actorId);
        assertThat(event).isEqualTo(new ReactionAddedEvent(reactionId, contentId,
                "urn:quietspace:post", "like", actorId));
    }
}

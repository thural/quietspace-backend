package dev.thural.quietspace.core.eventing;

import dev.thural.quietspace.core.shared.enums.ReactionType;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class ReactionAddedEventTest {

    @Test
    void record_exposesReactionFields() {
        var reactionId = UUID.randomUUID();
        var contentId = UUID.randomUUID();
        var actorId = UUID.randomUUID();
        var event = new ReactionAddedEvent(reactionId, contentId, "urn:quietspace:post", ReactionType.LIKE, actorId);

        assertThat(event.reactionId()).isEqualTo(reactionId);
        assertThat(event.contentId()).isEqualTo(contentId);
        assertThat(event.contentType()).isEqualTo("urn:quietspace:post");
        assertThat(event.reactionType()).isEqualTo(ReactionType.LIKE);
        assertThat(event.actorId()).isEqualTo(actorId);
        assertThat(event).isEqualTo(new ReactionAddedEvent(reactionId, contentId,
                "urn:quietspace:post", ReactionType.LIKE, actorId));
    }
}

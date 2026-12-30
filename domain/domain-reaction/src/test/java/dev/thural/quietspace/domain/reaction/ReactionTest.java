package dev.thural.quietspace.domain.reaction;

import dev.thural.quietspace.core.shared.enums.ReactionType;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ReactionTest {

    @Test
    void create_givenValidParams_shouldBuildReaction() {
        UUID userId = UUID.randomUUID();
        UUID contentId = UUID.randomUUID();

        Reaction reaction = Reaction.create(userId, "user", contentId, "urn:quietspace:post", ReactionType.LIKE);

        assertThat(reaction.getUserId()).isEqualTo(userId);
        assertThat(reaction.getContentId()).isEqualTo(contentId);
        assertThat(reaction.getContentType()).isEqualTo("urn:quietspace:post");
        assertThat(reaction.getReactionType()).isEqualTo(ReactionType.LIKE);
    }

    @Test
    void create_givenNullUserId_shouldThrow() {
        assertThatThrownBy(() -> Reaction.create(null, "user", UUID.randomUUID(),
                "urn:quietspace:post", ReactionType.LIKE))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void create_givenBlankUsername_shouldThrow() {
        assertThatThrownBy(() -> Reaction.create(UUID.randomUUID(), "  ", UUID.randomUUID(),
                "urn:quietspace:post", ReactionType.LIKE))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void create_givenNullContentId_shouldThrow() {
        assertThatThrownBy(() -> Reaction.create(UUID.randomUUID(), "user", null,
                "urn:quietspace:post", ReactionType.LIKE))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void create_givenNullContentType_shouldThrow() {
        assertThatThrownBy(() -> Reaction.create(UUID.randomUUID(), "user", UUID.randomUUID(),
                null, ReactionType.LIKE))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void create_givenNullReactionType_shouldThrow() {
        assertThatThrownBy(() -> Reaction.create(UUID.randomUUID(), "user", UUID.randomUUID(),
                "urn:quietspace:post", null))
                .isInstanceOf(IllegalArgumentException.class);
    }
}

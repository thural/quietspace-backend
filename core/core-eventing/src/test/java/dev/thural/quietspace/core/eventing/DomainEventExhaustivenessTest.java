package dev.thural.quietspace.core.eventing;

import dev.thural.quietspace.core.shared.enums.ReactionType;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class DomainEventExhaustivenessTest {

    private static final UUID ID = UUID.randomUUID();

    private static String classify(DomainEvent event) {
        return switch (event) {
            case UserRegisteredEvent e -> "user-registered";
            case UserDeletedEvent e -> "user-deleted";
            case UserFollowedEvent e -> "user-followed";
            case UserUnfollowedEvent e -> "user-unfollowed";
            case UserPrivacyChangedEvent e -> "user-privacy-changed";
            case PostCreatedEvent e -> "post-created";
            case CommentCreatedEvent e -> "comment-created";
            case MessageSentEvent e -> "message-sent";
            case ReactionAddedEvent e -> "reaction-added";
        };
    }

    @Test
    void switch_overEveryDomainEventVariant_isExhaustive() {
        assertThat(classify(new UserRegisteredEvent(ID, "user", "u@x.com", "123456"))).isEqualTo("user-registered");
        assertThat(classify(new UserDeletedEvent(ID))).isEqualTo("user-deleted");
        assertThat(classify(new UserFollowedEvent(ID, ID))).isEqualTo("user-followed");
        assertThat(classify(new UserUnfollowedEvent(ID, ID))).isEqualTo("user-unfollowed");
        assertThat(classify(new UserPrivacyChangedEvent(ID, true))).isEqualTo("user-privacy-changed");
        assertThat(classify(new PostCreatedEvent(ID, ID, "title", "body"))).isEqualTo("post-created");
        assertThat(classify(new CommentCreatedEvent(ID, ID, ID, "text"))).isEqualTo("comment-created");
        assertThat(classify(new MessageSentEvent(ID, ID, ID, "text"))).isEqualTo("message-sent");
        assertThat(classify(new ReactionAddedEvent(ID, ID, "urn:quietspace:post", ReactionType.LIKE, ID))).isEqualTo("reaction-added");
    }
}

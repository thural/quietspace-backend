package dev.thural.quietspace.core.eventing;

import dev.thural.quietspace.core.shared.enums.ReactionType;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.params.provider.Arguments.arguments;

class DomainEventValidationTest {

    static Stream<Arguments> invalidEvents() {
        UUID id = UUID.randomUUID();
        return Stream.of(
                arguments("UserRegisteredEvent", "userId is required",
                        (Executable) () -> new UserRegisteredEvent(null, "user", "u@x.com", "123456")),
                arguments("UserDeletedEvent", "userId is required",
                        (Executable) () -> new UserDeletedEvent(null)),
                arguments("UserFollowedEvent", "followerId is required",
                        (Executable) () -> new UserFollowedEvent(null, id)),
                arguments("UserUnfollowedEvent", "followerId is required",
                        (Executable) () -> new UserUnfollowedEvent(null, id)),
                arguments("UserPrivacyChangedEvent", "userId is required",
                        (Executable) () -> new UserPrivacyChangedEvent(null, true)),
                arguments("PostCreatedEvent", "postId is required",
                        (Executable) () -> new PostCreatedEvent(null, id, "title", "body")),
                arguments("CommentCreatedEvent", "commentId is required",
                        (Executable) () -> new CommentCreatedEvent(null, id, id, "text")),
                arguments("MessageSentEvent", "messageId is required",
                        (Executable) () -> new MessageSentEvent(null, id, id, "text")),
                arguments("ReactionAddedEvent", "reactionId is required",
                        (Executable) () -> new ReactionAddedEvent(null, id, "urn:quietspace:post", ReactionType.LIKE, id))
        );
    }

    @ParameterizedTest(name = "{0} rejects null identifier")
    @MethodSource("invalidEvents")
    void constructor_givenMissingRequiredIdentifier_throwsNullPointerException(
            String eventName, String expectedMessage, Executable construction) {
        assertThatThrownBy(construction::execute)
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining(expectedMessage);
    }
}

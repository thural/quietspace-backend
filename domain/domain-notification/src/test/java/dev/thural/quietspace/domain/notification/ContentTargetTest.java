package dev.thural.quietspace.domain.notification;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.params.provider.Arguments.arguments;

class ContentTargetTest {

    static Stream<Arguments> validTargets() {
        return Stream.of(
                arguments("urn:quietspace:post", new PostTarget()),
                arguments("POST", new PostTarget()),
                arguments("urn:quietspace:comment", new CommentTarget()),
                arguments("COMMENT", new CommentTarget()),
                arguments("urn:quietspace:message", new MessageTarget()),
                arguments("MESSAGE", new MessageTarget()),
                arguments("urn:quietspace:user", new UserTarget()),
                arguments("USER", new UserTarget())
        );
    }

    @ParameterizedTest(name = "{0} parses to {1}")
    @MethodSource("validTargets")
    void parse_givenCanonicalOrLegacyContentType_returnsTarget(String input, ContentTarget expected) {
        assertThat(ContentTarget.parse(input)).isEqualTo(expected);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "post", "urn:quietspace:article", "UNKNOWN"})
    void parse_givenBlankOrUnknownContentType_throwsIllegalArgumentException(String input) {
        assertThatThrownBy(() -> ContentTarget.parse(input))
                .isInstanceOf(IllegalArgumentException.class);
    }
}

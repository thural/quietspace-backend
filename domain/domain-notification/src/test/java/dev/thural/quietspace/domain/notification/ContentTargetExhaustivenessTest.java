package dev.thural.quietspace.domain.notification;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ContentTargetExhaustivenessTest {

    private static String classify(ContentTarget target) {
        return switch (target) {
            case PostTarget p -> "post";
            case CommentTarget c -> "comment";
            case MessageTarget m -> "message";
            case UserTarget u -> "user";
        };
    }

    @Test
    void switch_overEveryContentTargetVariant_isExhaustive() {
        assertThat(classify(new PostTarget())).isEqualTo("post");
        assertThat(classify(new CommentTarget())).isEqualTo("comment");
        assertThat(classify(new MessageTarget())).isEqualTo("message");
        assertThat(classify(new UserTarget())).isEqualTo("user");
    }
}

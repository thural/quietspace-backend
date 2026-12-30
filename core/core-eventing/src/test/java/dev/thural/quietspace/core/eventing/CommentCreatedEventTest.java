package dev.thural.quietspace.core.eventing;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class CommentCreatedEventTest {

    @Test
    void record_exposesCommentFields() {
        var commentId = UUID.randomUUID();
        var postId = UUID.randomUUID();
        var authorId = UUID.randomUUID();
        var event = new CommentCreatedEvent(commentId, postId, authorId, "nice post");

        assertThat(event.commentId()).isEqualTo(commentId);
        assertThat(event.postId()).isEqualTo(postId);
        assertThat(event.authorId()).isEqualTo(authorId);
        assertThat(event.text()).isEqualTo("nice post");
        assertThat(event).isEqualTo(new CommentCreatedEvent(commentId, postId, authorId, "nice post"));
    }
}

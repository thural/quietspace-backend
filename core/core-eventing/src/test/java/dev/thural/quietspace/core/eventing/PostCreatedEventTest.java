package dev.thural.quietspace.core.eventing;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class PostCreatedEventTest {

    @Test
    void record_exposesPostFields() {
        var postId = UUID.randomUUID();
        var authorId = UUID.randomUUID();
        var event = new PostCreatedEvent(postId, authorId, "title", "body");

        assertThat(event.postId()).isEqualTo(postId);
        assertThat(event.authorId()).isEqualTo(authorId);
        assertThat(event.title()).isEqualTo("title");
        assertThat(event.text()).isEqualTo("body");
        assertThat(event).isEqualTo(new PostCreatedEvent(postId, authorId, "title", "body"));
    }
}

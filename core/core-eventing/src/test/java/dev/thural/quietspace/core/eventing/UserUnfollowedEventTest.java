package dev.thural.quietspace.core.eventing;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class UserUnfollowedEventTest {

    @Test
    void record_exposesParticipantIds() {
        var followerId = UUID.randomUUID();
        var followedId = UUID.randomUUID();
        var event = new UserUnfollowedEvent(followerId, followedId);

        assertThat(event.followerId()).isEqualTo(followerId);
        assertThat(event.followedId()).isEqualTo(followedId);
        assertThat(event).isEqualTo(new UserUnfollowedEvent(followerId, followedId));
    }
}

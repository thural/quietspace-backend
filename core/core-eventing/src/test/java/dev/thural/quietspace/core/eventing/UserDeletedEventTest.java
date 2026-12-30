package dev.thural.quietspace.core.eventing;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class UserDeletedEventTest {

    @Test
    void record_exposesUserIdAndValueEquality() {
        var userId = UUID.randomUUID();
        var event = new UserDeletedEvent(userId);

        assertThat(event.userId()).isEqualTo(userId);
        assertThat(event).isEqualTo(new UserDeletedEvent(userId));
    }
}

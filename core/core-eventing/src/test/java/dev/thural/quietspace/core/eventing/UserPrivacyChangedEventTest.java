package dev.thural.quietspace.core.eventing;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class UserPrivacyChangedEventTest {

    @Test
    void record_exposesUserIdAndPrivacyFlag() {
        var userId = UUID.randomUUID();
        var event = new UserPrivacyChangedEvent(userId, true);

        assertThat(event.userId()).isEqualTo(userId);
        assertThat(event.isPrivate()).isTrue();
        assertThat(event).isEqualTo(new UserPrivacyChangedEvent(userId, true));
    }
}

package dev.thural.quietspace.core.eventing;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class UserRegisteredEventTest {

    @Test
    void record_exposesAllFieldsAndValueEquality() {
        var userId = UUID.randomUUID();
        var event = new UserRegisteredEvent(userId, "john", "john@example.com", "123456");

        assertThat(event.userId()).isEqualTo(userId);
        assertThat(event.username()).isEqualTo("john");
        assertThat(event.email()).isEqualTo("john@example.com");
        assertThat(event.activationCode()).isEqualTo("123456");
        assertThat(event).isEqualTo(new UserRegisteredEvent(userId, "john", "john@example.com", "123456"));
    }
}

package dev.thural.quietspace.core.eventing;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class MessageSentEventTest {

    @Test
    void record_exposesMessageFields() {
        var messageId = UUID.randomUUID();
        var chatId = UUID.randomUUID();
        var senderId = UUID.randomUUID();
        var event = new MessageSentEvent(messageId, chatId, senderId, "hello");

        assertThat(event.messageId()).isEqualTo(messageId);
        assertThat(event.chatId()).isEqualTo(chatId);
        assertThat(event.senderId()).isEqualTo(senderId);
        assertThat(event.text()).isEqualTo("hello");
        assertThat(event).isEqualTo(new MessageSentEvent(messageId, chatId, senderId, "hello"));
    }
}

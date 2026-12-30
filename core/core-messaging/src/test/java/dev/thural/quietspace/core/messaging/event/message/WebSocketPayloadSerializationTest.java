package dev.thural.quietspace.core.messaging.event.message;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class WebSocketPayloadSerializationTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void serialize_givenChatServerEvents_shouldEmitStableTypeDiscriminator() {
        UUID chatId = UUID.randomUUID();
        UUID actorId = UUID.randomUUID();
        UUID messageId = UUID.randomUUID();

        assertThat(readTree(new MessagePosted(messageId, chatId, actorId, actorId, "hi", false, "user"))
                .get("type").asText()).isEqualTo("MESSAGE_POSTED");
        assertThat(readTree(new MessageDeleted(chatId, actorId, messageId))
                .get("type").asText()).isEqualTo("DELETE_MESSAGE");
        assertThat(readTree(new MessageSeen(chatId, messageId))
                .get("type").asText()).isEqualTo("SEEN_MESSAGE");
        assertThat(readTree(new MemberJoined(chatId, actorId, actorId, "added"))
                .get("type").asText()).isEqualTo("JOINED_CHAT");
        assertThat(readTree(new MemberLeft(chatId, actorId, "left"))
                .get("type").asText()).isEqualTo("LEFT_CHAT");
        assertThat(readTree(new TypingChanged(chatId, actorId, true))
                .get("type").asText()).isEqualTo("TYPING_CHANGED");
        assertThat(readTree(new CommandRejected("failed", new LeaveChat(chatId)))
                .get("type").asText()).isEqualTo("EXCEPTION");
    }

    @Test
    void serialize_givenTypingChanged_shouldUseIsTypingWireField() {
        JsonNode tree = readTree(new TypingChanged(UUID.randomUUID(), UUID.randomUUID(), true));

        assertThat(tree.get("isTyping").asBoolean()).isTrue();
    }

    @Test
    void deserialize_givenChangeTypingStatusJson_shouldBindIsTyping() {
        UUID chatId = UUID.randomUUID();

        ChangeTypingStatus command = objectMapper.readValue(
                "{\"chatId\":\"" + chatId + "\",\"isTyping\":true}",
                ChangeTypingStatus.class);

        assertThat(command.chatId()).isEqualTo(chatId);
        assertThat(command.isTyping()).isTrue();
    }

    @Test
    void deserialize_givenLegacyMessagePayload_shouldBindSendMessage() {
        UUID chatId = UUID.randomUUID();
        UUID senderId = UUID.randomUUID();
        UUID recipientId = UUID.randomUUID();

        SendMessage command = objectMapper.readValue(
                "{\"chatId\":\"" + chatId + "\",\"senderId\":\"" + senderId
                        + "\",\"recipientId\":\"" + recipientId + "\",\"text\":\"legacy\"}",
                SendMessage.class);

        assertThat(command).isEqualTo(new SendMessage(chatId, recipientId, "legacy"));
    }

    @Test
    void serialize_givenPresenceEvents_shouldRetainLegacyMessageAndTypeFields() {
        JsonNode online = readTree(new UserOnline("alice"));
        JsonNode offline = readTree(new UserOffline("alice"));

        assertThat(online.get("username").asText()).isEqualTo("alice");
        assertThat(online.get("message").asText()).isEqualTo("alice");
        assertThat(online.get("type").asText()).isEqualTo("CONNECT");
        assertThat(offline.get("username").asText()).isEqualTo("alice");
        assertThat(offline.get("message").asText()).isEqualTo("alice");
        assertThat(offline.get("type").asText()).isEqualTo("DISCONNECT");
    }

    private JsonNode readTree(Object value) {
        return objectMapper.readTree(objectMapper.writeValueAsString(value));
    }
}

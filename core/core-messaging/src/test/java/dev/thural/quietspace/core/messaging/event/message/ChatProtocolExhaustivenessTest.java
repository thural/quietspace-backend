package dev.thural.quietspace.core.messaging.event.message;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class ChatProtocolExhaustivenessTest {

    private static final UUID CHAT_ID = UUID.randomUUID();
    private static final UUID ACTOR_ID = UUID.randomUUID();
    private static final UUID MESSAGE_ID = UUID.randomUUID();

    private static String classifyCommand(ChatCommand command) {
        return switch (command) {
            case SendMessage s -> "send-message";
            case DeleteMessage d -> "delete-message";
            case MarkMessageSeen m -> "mark-message-seen";
            case JoinChat j -> "join-chat";
            case LeaveChat l -> "leave-chat";
            case ChangeTypingStatus t -> "change-typing-status";
        };
    }

    private static String classifyEvent(ChatServerEvent event) {
        return switch (event) {
            case MessagePosted m -> "message-posted";
            case MessageDeleted d -> "message-deleted";
            case MessageSeen s -> "message-seen";
            case MemberJoined j -> "member-joined";
            case MemberLeft l -> "member-left";
            case TypingChanged t -> "typing-changed";
            case CommandRejected r -> "command-rejected";
        };
    }

    @Test
    void switch_overEveryChatCommandVariant_isExhaustive() {
        assertThat(classifyCommand(new SendMessage(CHAT_ID, ACTOR_ID, "hi"))).isEqualTo("send-message");
        assertThat(classifyCommand(new DeleteMessage(MESSAGE_ID))).isEqualTo("delete-message");
        assertThat(classifyCommand(new MarkMessageSeen(MESSAGE_ID))).isEqualTo("mark-message-seen");
        assertThat(classifyCommand(new JoinChat(CHAT_ID, ACTOR_ID))).isEqualTo("join-chat");
        assertThat(classifyCommand(new LeaveChat(CHAT_ID))).isEqualTo("leave-chat");
        assertThat(classifyCommand(new ChangeTypingStatus(CHAT_ID, true))).isEqualTo("change-typing-status");
    }

    @Test
    void switch_overEveryChatServerEventVariant_isExhaustive() {
        assertThat(classifyEvent(new MessagePosted(MESSAGE_ID, CHAT_ID, ACTOR_ID, ACTOR_ID, "hi", false, "user"))).isEqualTo("message-posted");
        assertThat(classifyEvent(new MessageDeleted(CHAT_ID, ACTOR_ID, MESSAGE_ID))).isEqualTo("message-deleted");
        assertThat(classifyEvent(new MessageSeen(CHAT_ID, MESSAGE_ID))).isEqualTo("message-seen");
        assertThat(classifyEvent(new MemberJoined(CHAT_ID, ACTOR_ID, ACTOR_ID, "added"))).isEqualTo("member-joined");
        assertThat(classifyEvent(new MemberLeft(CHAT_ID, ACTOR_ID, "left"))).isEqualTo("member-left");
        assertThat(classifyEvent(new TypingChanged(CHAT_ID, ACTOR_ID, true))).isEqualTo("typing-changed");
        assertThat(classifyEvent(new CommandRejected("failed", new LeaveChat(CHAT_ID)))).isEqualTo("command-rejected");
    }
}

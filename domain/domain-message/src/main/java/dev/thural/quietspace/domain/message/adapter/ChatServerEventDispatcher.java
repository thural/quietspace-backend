package dev.thural.quietspace.domain.message.adapter;

import dev.thural.quietspace.core.messaging.event.message.ChatCommand;
import dev.thural.quietspace.core.messaging.event.message.ChatServerEvent;
import dev.thural.quietspace.core.messaging.event.message.CommandRejected;
import dev.thural.quietspace.core.messaging.event.message.DeleteMessage;
import dev.thural.quietspace.core.messaging.event.message.JoinChat;
import dev.thural.quietspace.core.messaging.event.message.LeaveChat;
import dev.thural.quietspace.core.messaging.event.message.MarkMessageSeen;
import dev.thural.quietspace.core.messaging.event.message.MemberJoined;
import dev.thural.quietspace.core.messaging.event.message.MemberLeft;
import dev.thural.quietspace.core.messaging.event.message.MessageDeleted;
import dev.thural.quietspace.core.messaging.event.message.MessagePosted;
import dev.thural.quietspace.core.messaging.event.message.MessageSeen;
import dev.thural.quietspace.core.messaging.event.message.SendMessage;
import dev.thural.quietspace.core.messaging.event.message.TypingChanged;
import dev.thural.quietspace.core.messaging.event.message.ChangeTypingStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;

import static dev.thural.quietspace.core.messaging.constant.WebSocketPaths.CHAT_EVENT;
import static dev.thural.quietspace.core.messaging.constant.WebSocketPaths.ERROR_EVENT;
import static dev.thural.quietspace.core.messaging.constant.WebSocketPaths.PUBLIC_CHAT;

/**
 * Chooses the STOMP destination for every {@link ChatServerEvent} variant via
 * exhaustive switches, so adding an event or command variant fails compilation
 * here as well as in the controller.
 */
@Component
@RequiredArgsConstructor
public class ChatServerEventDispatcher {

    private final SimpMessagingTemplate template;

    public void dispatch(ChatServerEvent event) {
        String destination = switch (event) {
            case MessagePosted ignored -> PUBLIC_CHAT;
            case MessageDeleted ignored -> CHAT_EVENT;
            case MessageSeen ignored -> CHAT_EVENT;
            case MemberJoined ignored -> PUBLIC_CHAT;
            case MemberLeft ignored -> PUBLIC_CHAT;
            case TypingChanged ignored -> CHAT_EVENT;
            case CommandRejected rejected -> rejectedDestination(rejected);
        };
        template.convertAndSend(destination, event);
    }

    private String rejectedDestination(CommandRejected rejected) {
        ChatCommand payload = rejected.originalPayload();
        if (payload == null) {
            return ERROR_EVENT;
        }
        return switch (payload) {
            case SendMessage ignored -> PUBLIC_CHAT;
            case JoinChat ignored -> PUBLIC_CHAT;
            case LeaveChat ignored -> PUBLIC_CHAT;
            case DeleteMessage ignored -> CHAT_EVENT;
            case MarkMessageSeen ignored -> CHAT_EVENT;
            case ChangeTypingStatus ignored -> CHAT_EVENT;
        };
    }
}

package dev.thural.quietspace.domain.message.controller;

import dev.thural.quietspace.core.messaging.event.message.ChangeTypingStatus;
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
import dev.thural.quietspace.domain.chat.ChatService;
import dev.thural.quietspace.domain.message.MessageService;
import dev.thural.quietspace.domain.message.adapter.ChatServerEventDispatcher;
import dev.thural.quietspace.domain.message.dto.MessageRequest;
import dev.thural.quietspace.domain.message.dto.MessageResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.handler.annotation.DestinationVariable;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;

import java.security.Principal;
import java.util.UUID;
import java.util.function.Function;

import static dev.thural.quietspace.core.messaging.constant.WebSocketPaths.CHAT_EVENT;
import static dev.thural.quietspace.core.messaging.constant.WebSocketPaths.DELETE_MESSAGE;
import static dev.thural.quietspace.core.messaging.constant.WebSocketPaths.JOIN_CHAT;
import static dev.thural.quietspace.core.messaging.constant.WebSocketPaths.LEAVE_CHAT;
import static dev.thural.quietspace.core.messaging.constant.WebSocketPaths.PRIVATE_CHAT;
import static dev.thural.quietspace.core.messaging.constant.WebSocketPaths.PUBLIC_CHAT;
import static dev.thural.quietspace.core.messaging.constant.WebSocketPaths.SEEN_MESSAGE;
import static dev.thural.quietspace.core.messaging.constant.WebSocketPaths.TYPING_STATUS;

@Slf4j
@Controller
@RequiredArgsConstructor
@PreAuthorize("isAuthenticated()")
public class ChatWebSocketController {

    private final ChatService chatService;
    private final MessageService messageService;
    private final ChatServerEventDispatcher dispatcher;

    @MessageMapping(PUBLIC_CHAT)
    ChatServerEvent sendMessageToAll(@Payload SendMessage command, Principal principal) {
        log.warn("CHAT WEBSOCKET: received message at {}: {}", PUBLIC_CHAT, command.text());
        return execute(command, principal, actorId -> new MessagePosted(
                null,
                command.chatId(),
                actorId,
                command.recipientId(),
                command.text(),
                false,
                null
        ));
    }

    @MessageMapping(PRIVATE_CHAT)
    ChatServerEvent sendMessageToUser(@Payload SendMessage command, Principal principal) {
        log.warn("received message at {} sent by principal", PRIVATE_CHAT);
        return execute(command, principal, actorId -> {
            MessageResponse saved = messageService.addMessage(MessageRequest.builder()
                    .chatId(command.chatId())
                    .senderId(actorId)
                    .recipientId(command.recipientId())
                    .text(command.text())
                    .build());
            return new MessagePosted(
                    saved.getId(),
                    saved.getChatId(),
                    saved.getSenderId(),
                    saved.getRecipientId(),
                    saved.getText(),
                    Boolean.TRUE.equals(saved.getIsSeen()),
                    saved.getSenderName()
            );
        });
    }

    @MessageMapping(DELETE_MESSAGE)
    ChatServerEvent deleteMessageById(@DestinationVariable UUID messageId, Principal principal) {
        return deleteMessage(new DeleteMessage(messageId), principal);
    }

    ChatServerEvent deleteMessage(DeleteMessage command, Principal principal) {
        log.info("deleting message with id {} ...", command.messageId());
        return execute(command, principal, actorId -> {
            MessageResponse deleted = messageService.deleteMessage(command.messageId())
                    .orElseThrow(() -> new IllegalStateException("Message not found"));
            UUID deletedId = deleted.getId() != null ? deleted.getId() : command.messageId();
            return new MessageDeleted(deleted.getChatId(), actorId, deletedId);
        });
    }

    @MessageMapping(SEEN_MESSAGE)
    ChatServerEvent markMessageSeenById(@DestinationVariable UUID messageId, Principal principal) {
        return markMessageSeen(new MarkMessageSeen(messageId), principal);
    }

    ChatServerEvent markMessageSeen(MarkMessageSeen command, Principal principal) {
        log.info("setting message with id {} as seen ...", command.messageId());
        return execute(command, principal, actorId -> {
            MessageResponse seen = messageService.setMessageSeen(command.messageId())
                    .orElseThrow(() -> new IllegalStateException("Message not found"));
            UUID seenId = seen.getId() != null ? seen.getId() : command.messageId();
            return new MessageSeen(seen.getChatId(), seenId);
        });
    }

    @MessageMapping(LEAVE_CHAT)
    ChatServerEvent processLeftChat(@Payload LeaveChat command, Principal principal) {
        log.warn("user is leaving chat {} ...", command.chatId());
        return execute(command, principal, actorId -> {
            chatService.removeMemberWithId(actorId, command.chatId());
            return new MemberLeft(command.chatId(), actorId, "user has left the chat");
        });
    }

    @MessageMapping(TYPING_STATUS)
    ChatServerEvent handleTypingStatus(@Payload ChangeTypingStatus command, Principal principal) {
        log.info("typing status changed for chat {}: {}", command.chatId(), command.isTyping());
        return execute(command, principal,
                actorId -> new TypingChanged(command.chatId(), actorId, command.isTyping()));
    }

    @MessageMapping(JOIN_CHAT)
    ChatServerEvent processJoinChat(@Payload JoinChat command, Principal principal) {
        log.info("user is being added to chat {} ...", command.chatId());
        return execute(command, principal, actorId -> {
            chatService.addMemberWithId(command.recipientId(), command.chatId());
            return new MemberJoined(
                    command.chatId(),
                    actorId,
                    command.recipientId(),
                    String.format("user %s has been added to chat %s ...",
                            command.recipientId(), command.chatId())
            );
        });
    }

    private ChatServerEvent execute(ChatCommand command, Principal principal,
                                    Function<UUID, ChatServerEvent> action) {
        ChatServerEvent event;
        try {
            UUID actorId = resolveActorId(principal);
            event = action.apply(actorId);
        } catch (Exception e) {
            log.warn("Rejecting {}: {}", command.getClass().getSimpleName(), e.getMessage());
            event = new CommandRejected(rejectionReason(command, e), command);
        }
        dispatcher.dispatch(event);
        return event;
    }

    private UUID resolveActorId(Principal principal) {
        if (principal == null || principal.getName() == null || principal.getName().isBlank()) {
            throw new IllegalArgumentException("missing authenticated principal");
        }
        try {
            return UUID.fromString(principal.getName());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("invalid authenticated principal", e);
        }
    }

    private String rejectionReason(ChatCommand command, Exception e) {
        String detail = e.getMessage() != null && !e.getMessage().isBlank()
                ? e.getMessage()
                : e.getClass().getSimpleName();
        return switch (command) {
            case SendMessage ignored -> "send message failed: " + detail;
            case DeleteMessage ignored -> "delete message failed: " + detail;
            case MarkMessageSeen ignored -> "mark message seen failed: " + detail;
            case JoinChat ignored -> "join chat failed: " + detail;
            case LeaveChat ignored -> "leave chat failed: " + detail;
            case ChangeTypingStatus ignored -> "change typing status failed: " + detail;
        };
    }
}

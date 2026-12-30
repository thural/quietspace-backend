package dev.thural.quietspace.domain.message.controller;

import dev.thural.quietspace.core.messaging.event.message.ChangeTypingStatus;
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
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.security.Principal;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ChatWebSocketControllerTest {

    @Mock
    private ChatService chatService;
    @Mock
    private MessageService messageService;
    @Mock
    private ChatServerEventDispatcher dispatcher;

    @InjectMocks
    private ChatWebSocketController controller;

    private final UUID chatId = UUID.randomUUID();
    private final UUID userId = UUID.randomUUID();
    private final UUID recipientId = UUID.randomUUID();
    private final UUID messageId = UUID.randomUUID();
    private final Principal principal = () -> userId.toString();

    private MessageResponse messageResponse() {
        return new MessageResponse(
                messageId,
                null,
                null,
                null,
                chatId,
                "hello",
                null,
                false,
                userId,
                recipientId,
                "user"
        );
    }

    @Test
    void sendMessageToAll_givenSendMessage_shouldReturnMessagePosted() {
        SendMessage command = new SendMessage(chatId, recipientId, "hi");

        ChatServerEvent result = controller.sendMessageToAll(command, principal);

        assertThat(result).isInstanceOfSatisfying(MessagePosted.class, event -> {
            assertThat(event.chatId()).isEqualTo(chatId);
            assertThat(event.senderId()).isEqualTo(userId);
            assertThat(event.recipientId()).isEqualTo(recipientId);
            assertThat(event.text()).isEqualTo("hi");
        });
        verify(dispatcher).dispatch(result);
    }

    @Test
    void sendMessageToUser_givenSendMessage_shouldPersistUsingPrincipalActorAndReturnMessagePosted() {
        SendMessage command = new SendMessage(chatId, recipientId, "hello");
        when(messageService.addMessage(any(MessageRequest.class))).thenReturn(messageResponse());

        ChatServerEvent result = controller.sendMessageToUser(command, principal);

        ArgumentCaptor<MessageRequest> requestCaptor = ArgumentCaptor.forClass(MessageRequest.class);
        verify(messageService).addMessage(requestCaptor.capture());
        MessageRequest sent = requestCaptor.getValue();
        assertThat(sent.getSenderId()).isEqualTo(userId);
        assertThat(sent.getChatId()).isEqualTo(chatId);
        assertThat(sent.getRecipientId()).isEqualTo(recipientId);
        assertThat(sent.getText()).isEqualTo("hello");
        assertThat(result).isInstanceOfSatisfying(MessagePosted.class, event -> {
            assertThat(event.id()).isEqualTo(messageId);
            assertThat(event.chatId()).isEqualTo(chatId);
            assertThat(event.senderId()).isEqualTo(userId);
            assertThat(event.text()).isEqualTo("hello");
        });
        verify(dispatcher).dispatch(result);
    }

    @Test
    void sendMessageToUser_givenServiceFailure_shouldReturnCommandRejected() {
        SendMessage command = new SendMessage(chatId, recipientId, "hello");
        when(messageService.addMessage(any(MessageRequest.class)))
                .thenThrow(new IllegalStateException("chat unavailable"));

        ChatServerEvent result = controller.sendMessageToUser(command, principal);

        assertThat(result).isInstanceOfSatisfying(CommandRejected.class, rejected -> {
            assertThat(rejected.reason()).contains("chat unavailable");
            assertThat(rejected.originalPayload()).isEqualTo(command);
        });
    }

    @Test
    void deleteMessage_givenDeleteSucceeds_shouldReturnMessageDeleted() {
        DeleteMessage command = new DeleteMessage(messageId);
        when(messageService.deleteMessage(messageId)).thenReturn(Optional.of(messageResponse()));

        ChatServerEvent result = controller.deleteMessage(command, principal);

        assertThat(result).isInstanceOfSatisfying(MessageDeleted.class, event -> {
            assertThat(event.chatId()).isEqualTo(chatId);
            assertThat(event.actorId()).isEqualTo(userId);
            assertThat(event.messageId()).isEqualTo(messageId);
        });
        verify(dispatcher).dispatch(result);
    }

    @Test
    void deleteMessage_givenDeleteFails_shouldReturnCommandRejected() {
        DeleteMessage command = new DeleteMessage(messageId);
        when(messageService.deleteMessage(messageId)).thenReturn(Optional.empty());

        ChatServerEvent result = controller.deleteMessage(command, principal);

        assertThat(result).isInstanceOfSatisfying(CommandRejected.class, rejected -> {
            assertThat(rejected.reason()).contains("Message not found");
            assertThat(rejected.originalPayload()).isEqualTo(command);
        });
    }

    @Test
    void markMessageSeen_givenSeenSucceeds_shouldReturnMessageSeen() {
        MarkMessageSeen command = new MarkMessageSeen(messageId);
        when(messageService.setMessageSeen(messageId)).thenReturn(Optional.of(messageResponse()));

        ChatServerEvent result = controller.markMessageSeen(command, principal);

        assertThat(result).isInstanceOfSatisfying(MessageSeen.class, event -> {
            assertThat(event.chatId()).isEqualTo(chatId);
            assertThat(event.messageId()).isEqualTo(messageId);
        });
        verify(dispatcher).dispatch(result);
    }

    @Test
    void markMessageSeen_givenMissingMessage_shouldReturnCommandRejected() {
        MarkMessageSeen command = new MarkMessageSeen(messageId);
        when(messageService.setMessageSeen(messageId)).thenReturn(Optional.empty());

        ChatServerEvent result = controller.markMessageSeen(command, principal);

        assertThat(result).isInstanceOfSatisfying(CommandRejected.class, rejected -> {
            assertThat(rejected.reason()).contains("Message not found");
            assertThat(rejected.originalPayload()).isEqualTo(command);
        });
    }

    @Test
    void processLeftChat_givenLeaveSucceeds_shouldRemovePrincipalMemberAndReturnMemberLeft() {
        LeaveChat command = new LeaveChat(chatId);

        ChatServerEvent result = controller.processLeftChat(command, principal);

        verify(chatService).removeMemberWithId(userId, chatId);
        assertThat(result).isInstanceOfSatisfying(MemberLeft.class, event -> {
            assertThat(event.chatId()).isEqualTo(chatId);
            assertThat(event.actorId()).isEqualTo(userId);
            assertThat(event.message()).contains("left the chat");
        });
        verify(dispatcher).dispatch(result);
    }

    @Test
    void processLeftChat_givenServiceFailure_shouldReturnCommandRejected() {
        LeaveChat command = new LeaveChat(chatId);
        doThrow(new IllegalStateException("gone")).when(chatService).removeMemberWithId(any(), any());

        ChatServerEvent result = controller.processLeftChat(command, principal);

        assertThat(result).isInstanceOfSatisfying(CommandRejected.class, rejected -> {
            assertThat(rejected.reason()).contains("gone");
            assertThat(rejected.originalPayload()).isEqualTo(command);
        });
    }

    @Test
    void handleTypingStatus_givenCommand_shouldReturnTypingChangedWithPrincipalActor() {
        ChangeTypingStatus command = new ChangeTypingStatus(chatId, true);

        ChatServerEvent result = controller.handleTypingStatus(command, principal);

        assertThat(result).isInstanceOfSatisfying(TypingChanged.class, event -> {
            assertThat(event.chatId()).isEqualTo(chatId);
            assertThat(event.actorId()).isEqualTo(userId);
            assertThat(event.isTyping()).isTrue();
        });
        verify(dispatcher).dispatch(result);
    }

    @Test
    void processJoinChat_givenJoinSucceeds_shouldAddMemberAndReturnMemberJoined() {
        JoinChat command = new JoinChat(chatId, recipientId);

        ChatServerEvent result = controller.processJoinChat(command, principal);

        verify(chatService).addMemberWithId(recipientId, chatId);
        assertThat(result).isInstanceOfSatisfying(MemberJoined.class, event -> {
            assertThat(event.chatId()).isEqualTo(chatId);
            assertThat(event.actorId()).isEqualTo(userId);
            assertThat(event.recipientId()).isEqualTo(recipientId);
            assertThat(event.message()).contains("added");
        });
        verify(dispatcher).dispatch(result);
    }

    @Test
    void processJoinChat_givenServiceFailure_shouldReturnCommandRejected() {
        JoinChat command = new JoinChat(chatId, recipientId);
        doThrow(new IllegalStateException("gone")).when(chatService).addMemberWithId(any(), any());

        ChatServerEvent result = controller.processJoinChat(command, principal);

        assertThat(result).isInstanceOfSatisfying(CommandRejected.class, rejected -> {
            assertThat(rejected.reason()).contains("gone");
            assertThat(rejected.originalPayload()).isEqualTo(command);
        });
    }

    @Test
    void execute_givenMissingPrincipal_shouldReturnCommandRejected() {
        LeaveChat command = new LeaveChat(chatId);

        ChatServerEvent result = controller.processLeftChat(command, null);

        assertThat(result).isInstanceOfSatisfying(CommandRejected.class, rejected -> {
            assertThat(rejected.reason()).contains("missing authenticated principal");
            assertThat(rejected.originalPayload()).isEqualTo(command);
        });
    }
}

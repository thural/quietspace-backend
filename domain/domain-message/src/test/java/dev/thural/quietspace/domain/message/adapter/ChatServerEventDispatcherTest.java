package dev.thural.quietspace.domain.message.adapter;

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
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.simp.SimpMessagingTemplate;

import java.util.UUID;
import java.util.stream.Stream;

import static dev.thural.quietspace.core.messaging.constant.WebSocketPaths.CHAT_EVENT;
import static dev.thural.quietspace.core.messaging.constant.WebSocketPaths.ERROR_EVENT;
import static dev.thural.quietspace.core.messaging.constant.WebSocketPaths.PUBLIC_CHAT;
import static org.junit.jupiter.params.provider.Arguments.arguments;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class ChatServerEventDispatcherTest {

    @Mock
    private SimpMessagingTemplate template;

    @InjectMocks
    private ChatServerEventDispatcher dispatcher;

    private static final UUID CHAT_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID ACTOR_ID = UUID.fromString("00000000-0000-0000-0000-000000000002");
    private static final UUID MESSAGE_ID = UUID.fromString("00000000-0000-0000-0000-000000000003");

    static Stream<Arguments> eventDestinations() {
        return Stream.of(
                arguments(new MessagePosted(MESSAGE_ID, CHAT_ID, ACTOR_ID, ACTOR_ID, "hi", false, "user"), PUBLIC_CHAT),
                arguments(new MessageDeleted(CHAT_ID, ACTOR_ID, MESSAGE_ID), CHAT_EVENT),
                arguments(new MessageSeen(CHAT_ID, MESSAGE_ID), CHAT_EVENT),
                arguments(new MemberJoined(CHAT_ID, ACTOR_ID, ACTOR_ID, "added"), PUBLIC_CHAT),
                arguments(new MemberLeft(CHAT_ID, ACTOR_ID, "left"), PUBLIC_CHAT),
                arguments(new TypingChanged(CHAT_ID, ACTOR_ID, true), CHAT_EVENT),
                arguments(new CommandRejected("failed"), ERROR_EVENT),
                arguments(new CommandRejected("failed", new SendMessage(CHAT_ID, ACTOR_ID, "hi")), PUBLIC_CHAT),
                arguments(new CommandRejected("failed", new DeleteMessage(MESSAGE_ID)), CHAT_EVENT),
                arguments(new CommandRejected("failed", new MarkMessageSeen(MESSAGE_ID)), CHAT_EVENT),
                arguments(new CommandRejected("failed", new ChangeTypingStatus(CHAT_ID, true)), CHAT_EVENT),
                arguments(new CommandRejected("failed", new JoinChat(CHAT_ID, ACTOR_ID)), PUBLIC_CHAT),
                arguments(new CommandRejected("failed", new LeaveChat(CHAT_ID)), PUBLIC_CHAT)
        );
    }

    @ParameterizedTest(name = "{0} is sent to {1}")
    @MethodSource("eventDestinations")
    void dispatch_givenEvent_shouldSendToVariantDestination(ChatServerEvent event, String destination) {
        dispatcher.dispatch(event);

        verify(template).convertAndSend(destination, event);
    }
}

package dev.thural.quietspace.core.messaging.event.listener;

import dev.thural.quietspace.core.messaging.event.message.UserOffline;
import dev.thural.quietspace.core.messaging.event.message.UserOnline;
import dev.thural.quietspace.core.messaging.port.WebSocketUserPort;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.Message;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.simp.SimpMessageSendingOperations;
import org.springframework.messaging.simp.SimpMessageType;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.messaging.SessionConnectEvent;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;

import java.security.Principal;

import static dev.thural.quietspace.core.shared.enums.StatusType.OFFLINE;
import static dev.thural.quietspace.core.shared.enums.StatusType.ONLINE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class SocketEventListenerTest {

    private static final String USERNAME = "00000000-0000-0000-0000-000000000001";

    @Mock
    private SimpMessageSendingOperations messageTemplate;
    @Mock
    private WebSocketUserPort userPort;

    @InjectMocks
    private SocketEventListener listener;

    private Message<byte[]> messageWithPrincipal(Principal principal) {
        SimpMessageHeaderAccessor accessor = SimpMessageHeaderAccessor.create(SimpMessageType.CONNECT);
        accessor.setUser(principal);
        accessor.setLeaveMutable(true);
        return MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());
    }

    @Test
    void extractUsernameFromSocketEvent_givenPrincipal_shouldReturnPrincipalName() {
        Principal principal = () -> USERNAME;

        String result = listener.extractUsernameFromSocketEvent(
                new SessionConnectEvent(this, messageWithPrincipal(principal)));

        assertThat(result).isEqualTo(USERNAME);
    }

    @Test
    void handleWebSocketConnect_givenPrincipal_shouldSetOnlineAndBroadcastUserOnline() {
        SessionConnectEvent event = new SessionConnectEvent(this, messageWithPrincipal(() -> USERNAME));

        listener.handleWebSocketConnect(event);

        verify(userPort).setOnlineStatus(USERNAME, ONLINE);
        verify(messageTemplate).convertAndSend("/public", new UserOnline(USERNAME));
    }

    @Test
    void handleWebSocketDisconnect_givenPrincipal_shouldSetOfflineAndBroadcastUserOffline() {
        SessionDisconnectEvent event = new SessionDisconnectEvent(
                this, messageWithPrincipal(() -> USERNAME), "session-1", CloseStatus.NORMAL);

        listener.handleWebSocketDisconnect(event);

        verify(userPort).setOnlineStatus(USERNAME, OFFLINE);
        verify(messageTemplate).convertAndSend("/public", new UserOffline(USERNAME));
    }

    @Test
    void handleWebSocketConnect_givenNoPrincipal_shouldIgnore() {
        SessionConnectEvent event = new SessionConnectEvent(this, messageWithPrincipal(null));

        listener.handleWebSocketConnect(event);

        verifyNoInteractions(userPort, messageTemplate);
    }
}

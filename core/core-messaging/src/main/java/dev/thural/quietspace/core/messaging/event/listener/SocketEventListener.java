package dev.thural.quietspace.core.messaging.event.listener;

import dev.thural.quietspace.core.messaging.event.message.UserOffline;
import dev.thural.quietspace.core.messaging.event.message.UserOnline;
import dev.thural.quietspace.core.messaging.port.WebSocketUserPort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.simp.SimpMessageSendingOperations;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.messaging.AbstractSubProtocolEvent;
import org.springframework.web.socket.messaging.SessionConnectEvent;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;

import java.security.Principal;

import static dev.thural.quietspace.core.shared.enums.StatusType.OFFLINE;
import static dev.thural.quietspace.core.shared.enums.StatusType.ONLINE;

@Slf4j
@Component
@RequiredArgsConstructor
public class SocketEventListener {

    private final SimpMessageSendingOperations messageTemplate;
    private final WebSocketUserPort userPort;

    String extractUsernameFromSocketEvent(AbstractSubProtocolEvent event) {
        SimpMessageHeaderAccessor headers = SimpMessageHeaderAccessor.wrap(event.getMessage());
        Principal user = headers.getUser();
        if (user == null) return null;
        return user.getName();
    }

    @EventListener
    void handleWebSocketDisconnect(SessionDisconnectEvent event) {
        String username = extractUsernameFromSocketEvent(event);
        if (username == null || username.isBlank()) {
            log.debug("Ignoring disconnect without an authenticated principal");
            return;
        }
        log.info("user has disconnected with username: {}", username);

        userPort.setOnlineStatus(username, OFFLINE);
        UserOffline payload = new UserOffline(username);

        // TODO: send only to followings instead of public
        messageTemplate.convertAndSend("/public", payload);
    }

    @EventListener
    void handleWebSocketConnect(SessionConnectEvent event) {
        String username = extractUsernameFromSocketEvent(event);
        if (username == null || username.isBlank()) {
            log.debug("Ignoring connect without an authenticated principal");
            return;
        }
        log.info("user has connected with username: {}", username);

        userPort.setOnlineStatus(username, ONLINE);
        UserOnline payload = new UserOnline(username);

        // TODO: send only to followings instead of public
        messageTemplate.convertAndSend("/public", payload);
    }

}

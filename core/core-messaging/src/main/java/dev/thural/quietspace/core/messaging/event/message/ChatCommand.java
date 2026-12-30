package dev.thural.quietspace.core.messaging.event.message;

/**
 * Inbound chat commands accepted from STOMP clients. Each variant is its own
 * immutable record; actor identity is always derived from the authenticated
 * WebSocket principal and never from client-supplied fields.
 */
public sealed interface ChatCommand
        permits SendMessage, DeleteMessage, MarkMessageSeen, JoinChat, LeaveChat, ChangeTypingStatus {
}

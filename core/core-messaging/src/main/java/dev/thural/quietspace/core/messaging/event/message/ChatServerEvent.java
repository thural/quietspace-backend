package dev.thural.quietspace.core.messaging.event.message;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Outbound chat protocol events. The {@code type} discriminator preserves the
 * existing STOMP wire values where a legacy equivalent exists.
 */
public sealed interface ChatServerEvent
        permits MessagePosted, MessageDeleted, MessageSeen, MemberJoined, MemberLeft, TypingChanged, CommandRejected {

    @JsonProperty("type")
    String type();
}

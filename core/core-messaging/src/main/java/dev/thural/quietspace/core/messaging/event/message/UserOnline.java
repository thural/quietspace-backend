package dev.thural.quietspace.core.messaging.event.message;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.Objects;

/**
 * Typed presence event emitted when a WebSocket session connects. The legacy
 * {@code message} and {@code type} wire fields are retained alongside the
 * typed {@code username} field for existing clients.
 */
public record UserOnline(String username) {

    public UserOnline {
        Objects.requireNonNull(username, "username must not be null");
    }

    @JsonProperty("type")
    public String type() {
        return "CONNECT";
    }

    @JsonProperty("message")
    public String message() {
        return username;
    }
}

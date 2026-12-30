package dev.thural.quietspace.core.shared.model;

import java.time.LocalDateTime;
import java.util.Objects;

public record NotFoundProblem(
        LocalDateTime timestamp,
        int status,
        String code,
        String message
) implements ApiProblem {

    public NotFoundProblem {
        Objects.requireNonNull(timestamp, "timestamp must not be null");
        if (status < 400 || status > 599) {
            throw new IllegalArgumentException("status must be an error HTTP status");
        }
        if (code == null || code.isBlank()) {
            throw new IllegalArgumentException("code must not be blank");
        }
        if (message == null || message.isBlank()) {
            throw new IllegalArgumentException("message must not be blank");
        }
    }
}

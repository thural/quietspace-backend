package dev.thural.quietspace.core.shared.model;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

public record ValidationProblem(
        LocalDateTime timestamp,
        int status,
        String code,
        String message,
        List<FieldValidationError> errors
) implements ApiProblem {

    public ValidationProblem {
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
        errors = errors == null ? List.of() : List.copyOf(errors);
    }

    public static ValidationProblem of(String message) {
        return of(message, List.of());
    }

    public static ValidationProblem of(String message, List<FieldValidationError> errors) {
        return new ValidationProblem(
                LocalDateTime.now(),
                400,
                "VALIDATION_ERROR",
                message,
                errors
        );
    }
}

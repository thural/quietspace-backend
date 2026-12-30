package dev.thural.quietspace.core.shared.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

import java.util.Locale;

/**
 * Supported reaction kinds. Serialized with the legacy lowercase wire values
 * ({@code like}/{@code dislike}) to preserve API and outbox compatibility;
 * decoding accepts either case.
 */
public enum ReactionType {
    LIKE("like"),
    DISLIKE("dislike");

    private final String wireValue;

    ReactionType(String wireValue) {
        this.wireValue = wireValue;
    }

    @JsonValue
    public String wireValue() {
        return wireValue;
    }

    @JsonCreator
    public static ReactionType from(String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("reaction type is required");
        }
        String normalized = value.trim().toUpperCase(Locale.ROOT);
        return switch (normalized) {
            case "LIKE" -> LIKE;
            case "DISLIKE" -> DISLIKE;
            default -> throw new IllegalArgumentException("unsupported reaction type: " + value);
        };
    }

    @Override
    public String toString() {
        return wireValue;
    }
}

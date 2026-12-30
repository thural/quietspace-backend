package dev.thural.quietspace.core.shared.model;

import com.fasterxml.jackson.annotation.JsonValue;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Typed validation field error. Serializes to the legacy single-entry map shape
 * ({@code {"field": "message"}}) so existing validation error payloads remain
 * wire-compatible.
 */
public record FieldValidationError(String field, String message) {

    public FieldValidationError {
        if (field == null || field.isBlank()) {
            throw new IllegalArgumentException("field is required");
        }
        if (message == null) {
            message = "invalid value";
        }
    }

    @JsonValue
    public Map<String, String> toLegacyMap() {
        Map<String, String> body = new LinkedHashMap<>();
        body.put(field, message);
        return body;
    }
}

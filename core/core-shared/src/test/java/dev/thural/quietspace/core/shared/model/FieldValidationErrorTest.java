package dev.thural.quietspace.core.shared.model;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FieldValidationErrorTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void constructor_givenValidFieldAndMessage_shouldStoreBoth() {
        var error = new FieldValidationError("username", "must not be blank");

        assertThat(error.field()).isEqualTo("username");
        assertThat(error.message()).isEqualTo("must not be blank");
    }

    @Test
    void constructor_givenNullMessage_shouldUseFallback() {
        var error = new FieldValidationError("username", null);

        assertThat(error.message()).isEqualTo("invalid value");
    }

    @Test
    void constructor_givenBlankField_shouldThrow() {
        assertThatThrownBy(() -> new FieldValidationError("  ", "message"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void serialization_shouldMatchLegacySingleEntryMapShape() throws Exception {
        var error = new FieldValidationError("username", "must not be blank");

        String json = objectMapper.writeValueAsString(error);

        assertThat(json).isEqualTo("{\"username\":\"must not be blank\"}");
    }

    @Test
    void listSerialization_shouldMatchLegacyValidationErrorListShape() throws Exception {
        var errors = java.util.List.of(new FieldValidationError("username", "must not be blank"));

        String json = objectMapper.writeValueAsString(errors);

        assertThat(json).isEqualTo("[{\"username\":\"must not be blank\"}]");
    }
}

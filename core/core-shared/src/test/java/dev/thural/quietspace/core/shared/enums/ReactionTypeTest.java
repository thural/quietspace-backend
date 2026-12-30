package dev.thural.quietspace.core.shared.enums;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ReactionTypeTest {

    @Test
    void wireValue_shouldUseLegacyLowercaseValues() {
        assertThat(ReactionType.LIKE.wireValue()).isEqualTo("like");
        assertThat(ReactionType.DISLIKE.wireValue()).isEqualTo("dislike");
    }

    @Test
    void from_givenLegacyLowercase_shouldResolveEnum() {
        assertThat(ReactionType.from("like")).isEqualTo(ReactionType.LIKE);
        assertThat(ReactionType.from("dislike")).isEqualTo(ReactionType.DISLIKE);
    }

    @Test
    void from_givenUppercase_shouldResolveEnum() {
        assertThat(ReactionType.from("LIKE")).isEqualTo(ReactionType.LIKE);
        assertThat(ReactionType.from("DISLIKE")).isEqualTo(ReactionType.DISLIKE);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"  ", "celebrate", "unknown"})
    void from_givenUnsupportedValue_shouldThrow(String value) {
        assertThatThrownBy(() -> ReactionType.from(value))
                .isInstanceOf(IllegalArgumentException.class);
    }
}

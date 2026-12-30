package dev.thural.quietspace.domain.reaction;

import dev.thural.quietspace.core.shared.enums.ReactionType;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ReactionTypeConverterTest {

    private final ReactionTypeConverter converter = new ReactionTypeConverter();

    @Test
    void convertToDatabaseColumn_shouldUseLegacyLowercaseValue() {
        assertThat(converter.convertToDatabaseColumn(ReactionType.LIKE)).isEqualTo("like");
        assertThat(converter.convertToDatabaseColumn(ReactionType.DISLIKE)).isEqualTo("dislike");
        assertThat(converter.convertToDatabaseColumn(null)).isNull();
    }

    @Test
    void convertToEntityAttribute_givenLegacyLowercase_shouldResolveEnum() {
        assertThat(converter.convertToEntityAttribute("like")).isEqualTo(ReactionType.LIKE);
        assertThat(converter.convertToEntityAttribute("dislike")).isEqualTo(ReactionType.DISLIKE);
        assertThat(converter.convertToEntityAttribute(null)).isNull();
    }

    @Test
    void convertToEntityAttribute_givenUppercase_shouldResolveEnum() {
        assertThat(converter.convertToEntityAttribute("LIKE")).isEqualTo(ReactionType.LIKE);
    }
}

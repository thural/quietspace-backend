package dev.thural.quietspace.domain.reaction;

import dev.thural.quietspace.core.shared.enums.ReactionType;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

/**
 * Persists reaction kinds with their legacy lowercase values so existing rows
 * remain readable after introducing the typed enum.
 */
@Converter(autoApply = true)
public class ReactionTypeConverter implements AttributeConverter<ReactionType, String> {

    @Override
    public String convertToDatabaseColumn(ReactionType attribute) {
        return attribute == null ? null : attribute.wireValue();
    }

    @Override
    public ReactionType convertToEntityAttribute(String dbData) {
        return dbData == null ? null : ReactionType.from(dbData);
    }
}

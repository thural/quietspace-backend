package dev.thural.quietspace.domain.message.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import dev.thural.quietspace.domain.photo.dto.PhotoResponse;

import java.time.OffsetDateTime;
import java.util.UUID;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record MessageResponse(
        UUID id,
        Integer version,
        OffsetDateTime createDate,
        OffsetDateTime updateDate,
        UUID chatId,
        String text,
        PhotoResponse photo,
        Boolean isSeen,
        UUID senderId,
        UUID recipientId,
        String senderName
) {
}

package dev.thural.quietspace.domain.notification.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import dev.thural.quietspace.domain.notification.NotificationType;

import java.time.OffsetDateTime;
import java.util.UUID;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record NotificationResponse(
        UUID id,
        Integer version,
        OffsetDateTime createDate,
        OffsetDateTime updateDate,
        UUID actorId,
        UUID contentId,
        Boolean isSeen,
        String username,
        NotificationType type
) {
}

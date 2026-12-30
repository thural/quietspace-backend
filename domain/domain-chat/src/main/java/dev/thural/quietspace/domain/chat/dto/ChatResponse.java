package dev.thural.quietspace.domain.chat.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import dev.thural.quietspace.domain.user.dto.UserResponse;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ChatResponse(
        UUID id,
        Integer version,
        OffsetDateTime createDate,
        OffsetDateTime updateDate,
        List<UUID> userIds,
        List<UserResponse> members,
        ChatMessageView recentMessage
) {
    public ChatResponse {
        userIds = userIds == null ? null : List.copyOf(userIds);
        members = members == null ? null : List.copyOf(members);
    }
}

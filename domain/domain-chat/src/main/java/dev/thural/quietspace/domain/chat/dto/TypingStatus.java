package dev.thural.quietspace.domain.chat.dto;

import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TypingStatus {

    @NotNull(message = "chat id must not be null")
    private UUID chatId;

    @NotNull(message = "user id must not be null")
    private UUID userId;

    @NotNull(message = "typing status must not be null")
    private Boolean isTyping;

}

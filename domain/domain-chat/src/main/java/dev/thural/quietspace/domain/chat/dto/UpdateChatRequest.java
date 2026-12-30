package dev.thural.quietspace.domain.chat.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UpdateChatRequest {

    @NotBlank(message = "chat name must not be blank")
    private String name;

}

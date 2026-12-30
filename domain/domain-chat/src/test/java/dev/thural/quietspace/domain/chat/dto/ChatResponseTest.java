package dev.thural.quietspace.domain.chat.dto;

import dev.thural.quietspace.domain.user.dto.UserResponse;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class ChatResponseTest {

    @Test
    void constructor_givenMutableLists_shouldDefensivelyCopy() {
        UUID userId = UUID.randomUUID();
        List<UUID> userIds = new ArrayList<>(List.of(userId));
        List<UserResponse> members = new ArrayList<>();

        ChatResponse response = new ChatResponse(
                null, null, null, null, userIds, members, null);

        userIds.clear();
        members.clear();

        assertThat(response.userIds()).containsExactly(userId);
        assertThat(response.members()).isEmpty();
    }

    @Test
    void constructor_givenNullLists_shouldPreserveNull() {
        ChatResponse response = new ChatResponse(
                null, null, null, null, null, null, null);

        assertThat(response.userIds()).isNull();
        assertThat(response.members()).isNull();
    }

}

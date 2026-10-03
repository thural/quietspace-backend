package dev.thural.quietspace.domain.reaction;

import dev.thural.quietspace.domain.reaction.dto.ReactionRequest;
import dev.thural.quietspace.domain.reaction.dto.ReactionResponse;
import dev.thural.quietspace.domain.user.User;
import dev.thural.quietspace.domain.user.api.UserQueryPort;
import dev.thural.quietspace.domain.user.api.dto.UserSummaryDTO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ReactionMapperTest {

    @Mock
    private UserQueryPort userQueryPort;

    @InjectMocks
    private ReactionMapper reactionMapper;

    private ReactionRequest reactionRequest;
    private Reaction reaction;
    private User user;
    private UUID reactionId;
    private UUID userId;
    private UUID contentId;

    @BeforeEach
    void setUp() {
        reactionId = UUID.randomUUID();
        userId = UUID.randomUUID();
        contentId = UUID.randomUUID();

        user = User.builder()
                .id(userId)
                .username("testuser")
                .email("test@test.com")
                .build();

        reactionRequest = ReactionRequest.builder()
                .userId(userId)
                .contentId(contentId)
                .contentType("urn:quietspace:post")
                .reactionType("like")
                .build();

        reaction = Reaction.builder()
                .id(reactionId)
                .userId(userId)
                .username("testuser")
                .contentId(contentId)
                .contentType("urn:quietspace:post")
                .reactionType("like")
                .createDate(OffsetDateTime.now())
                .updateDate(OffsetDateTime.now())
                .build();
    }

    @Test
    void reactionRequestToEntity_shouldConvertRequestToEntity() {
        // Given
        when(userQueryPort.getUserSummary(userId)).thenReturn(Optional.of(new UserSummaryDTO(userId, "testuser", "Test User", null, null)));

        // When
        Reaction result = reactionMapper.reactionRequestToEntity(reactionRequest);

        // Then
        assertThat(result).isNotNull();
        assertThat(result.getUserId()).isEqualTo(reactionRequest.getUserId());
        assertThat(result.getContentId()).isEqualTo(reactionRequest.getContentId());
        assertThat(result.getContentType()).isEqualTo(reactionRequest.getContentType());
        assertThat(result.getReactionType()).isEqualTo(reactionRequest.getReactionType());
        assertThat(result.getUsername()).isEqualTo(user.getUsername());

        verify(userQueryPort).getUserSummary(userId);
    }

    @Test
    void reactionRequestToEntity_shouldHandleNullUsernameWhenUserNotFound() {
        // Given
        when(userQueryPort.getUserSummary(userId)).thenReturn(Optional.empty());

        // When
        Reaction result = reactionMapper.reactionRequestToEntity(reactionRequest);

        // Then
        assertThat(result).isNotNull();
        assertThat(result.getUserId()).isEqualTo(reactionRequest.getUserId());
        assertThat(result.getContentId()).isEqualTo(reactionRequest.getContentId());
        assertThat(result.getContentType()).isEqualTo(reactionRequest.getContentType());
        assertThat(result.getReactionType()).isEqualTo(reactionRequest.getReactionType());
        assertThat(result.getUsername()).isNull();

        verify(userQueryPort).getUserSummary(userId);
    }

    @Test
    void reactionRequestToEntity_shouldHandleDifferentReactionTypes() {
        // Test all reaction kinds, including a future custom kind
        String[] reactionTypes = {"like", "dislike", "celebrate"};
        
        for (String type : reactionTypes) {
            // Given
            reactionRequest.setReactionType(type);
            when(userQueryPort.getUserSummary(userId)).thenReturn(Optional.of(new UserSummaryDTO(userId, "testuser", "Test User", null, null)));

            // When
            Reaction result = reactionMapper.reactionRequestToEntity(reactionRequest);

            // Then
            assertThat(result).isNotNull();
            assertThat(result.getReactionType()).isEqualTo(type);

            // Reset for next iteration
            reset(userQueryPort);
        }
    }

    @Test
    void reactionRequestToEntity_shouldHandleDifferentEntityTypes() {
        // Test content addresses, including a future content kind needing no engine change
        String[] entityTypes = {
            "urn:quietspace:post",
            "urn:quietspace:comment",
            "urn:quietspace:message",
            "urn:quietspace:user",
            "urn:quietspace:article"};
        
        for (String type : entityTypes) {
            // Given
            reactionRequest.setContentType(type);
            when(userQueryPort.getUserSummary(userId)).thenReturn(Optional.of(new UserSummaryDTO(userId, "testuser", "Test User", null, null)));

            // When
            Reaction result = reactionMapper.reactionRequestToEntity(reactionRequest);

            // Then
            assertThat(result).isNotNull();
            assertThat(result.getContentType()).isEqualTo(type);

            // Reset for next iteration
            reset(userQueryPort);
        }
    }

    @Test
    void reactionEntityToResponse_shouldConvertEntityToResponse() {
        // When
        ReactionResponse result = reactionMapper.reactionEntityToResponse(reaction);

        // Then
        assertThat(result).isNotNull();
        assertThat(result.getId()).isEqualTo(reaction.getId());
        assertThat(result.getUserId()).isEqualTo(reaction.getUserId());
        assertThat(result.getContentId()).isEqualTo(reaction.getContentId());
        assertThat(result.getUsername()).isEqualTo(reaction.getUsername());
        assertThat(result.getReactionType()).isEqualTo(reaction.getReactionType());
        assertThat(result.getCreateDate()).isEqualTo(reaction.getCreateDate());
        assertThat(result.getUpdateDate()).isEqualTo(reaction.getUpdateDate());
    }

    @Test
    void reactionEntityToResponse_shouldHandleNullFields() {
        // Given
        reaction.setUsername(null);
        reaction.setReactionType(null);

        // When
        ReactionResponse result = reactionMapper.reactionEntityToResponse(reaction);

        // Then
        assertThat(result).isNotNull();
        assertThat(result.getUsername()).isNull();
        assertThat(result.getReactionType()).isNull();
    }

    @Test
    void reactionEntityToResponse_shouldHandleLikeReaction() {
        // Given
        reaction.setReactionType("like");

        // When
        ReactionResponse result = reactionMapper.reactionEntityToResponse(reaction);

        // Then
        assertThat(result).isNotNull();
        assertThat(result.getReactionType()).isEqualTo("like");
    }

    @Test
    void reactionEntityToResponse_shouldHandleDislikeReaction() {
        // Given
        reaction.setReactionType("dislike");

        // When
        ReactionResponse result = reactionMapper.reactionEntityToResponse(reaction);

        // Then
        assertThat(result).isNotNull();
        assertThat(result.getReactionType()).isEqualTo("dislike");
    }

    @Test
    void getUserNameById_shouldReturnUsernameWhenUserFound() {
        // Given
        when(userQueryPort.getUserSummary(userId)).thenReturn(Optional.of(new UserSummaryDTO(userId, "testuser", "Test User", null, null)));

        // When
        String result = reactionMapper.getUserNameById(userId);

        // Then
        assertThat(result).isEqualTo(user.getUsername());
        verify(userQueryPort).getUserSummary(userId);
    }

    @Test
    void getUserNameById_shouldReturnNullWhenUserNotFound() {
        // Given
        when(userQueryPort.getUserSummary(userId)).thenReturn(Optional.empty());

        // When
        String result = reactionMapper.getUserNameById(userId);

        // Then
        assertThat(result).isNull();
        verify(userQueryPort).getUserSummary(userId);
    }

    @Test
    void reactionRequestToEntity_shouldCopyAllRequestFields() {
        // Given
        when(userQueryPort.getUserSummary(userId)).thenReturn(Optional.of(new UserSummaryDTO(userId, "testuser", "Test User", null, null)));

        // When
        Reaction result = reactionMapper.reactionRequestToEntity(reactionRequest);

        // Then
        assertThat(result).isNotNull();
        assertThat(result.getUserId()).isEqualTo(reactionRequest.getUserId());
        assertThat(result.getContentId()).isEqualTo(reactionRequest.getContentId());
        assertThat(result.getContentType()).isEqualTo(reactionRequest.getContentType());
        assertThat(result.getReactionType()).isEqualTo(reactionRequest.getReactionType());
        // BeanUtils.copyProperties should copy all matching fields
        // Username is set separately

        verify(userQueryPort).getUserSummary(userId);
    }

    @Test
    void reactionEntityToResponse_shouldCopyAllEntityFields() {
        // When
        ReactionResponse result = reactionMapper.reactionEntityToResponse(reaction);

        // Then
        assertThat(result).isNotNull();
        assertThat(result.getId()).isEqualTo(reaction.getId());
        assertThat(result.getUserId()).isEqualTo(reaction.getUserId());
        assertThat(result.getContentId()).isEqualTo(reaction.getContentId());
        assertThat(result.getUsername()).isEqualTo(reaction.getUsername());
        assertThat(result.getReactionType()).isEqualTo(reaction.getReactionType());
        assertThat(result.getCreateDate()).isEqualTo(reaction.getCreateDate());
        assertThat(result.getUpdateDate()).isEqualTo(reaction.getUpdateDate());
        // BeanUtils.copyProperties should copy all matching fields
    }

    @Test
    void reactionRequestToEntity_shouldHandlePostReaction() {
        // Given
        reactionRequest.setContentType("urn:quietspace:post");
        when(userQueryPort.getUserSummary(userId)).thenReturn(Optional.of(new UserSummaryDTO(userId, "testuser", "Test User", null, null)));

        // When
        Reaction result = reactionMapper.reactionRequestToEntity(reactionRequest);

        // Then
        assertThat(result).isNotNull();
        assertThat(result.getContentType()).isEqualTo("urn:quietspace:post");

        verify(userQueryPort).getUserSummary(userId);
    }

    @Test
    void reactionRequestToEntity_shouldHandleCommentReaction() {
        // Given
        reactionRequest.setContentType("urn:quietspace:comment");
        when(userQueryPort.getUserSummary(userId)).thenReturn(Optional.of(new UserSummaryDTO(userId, "testuser", "Test User", null, null)));

        // When
        Reaction result = reactionMapper.reactionRequestToEntity(reactionRequest);

        // Then
        assertThat(result).isNotNull();
        assertThat(result.getContentType()).isEqualTo("urn:quietspace:comment");

        verify(userQueryPort).getUserSummary(userId);
    }

    @Test
    void reactionRequestToEntity_shouldHandleMessageReaction() {
        // Given
        reactionRequest.setContentType("urn:quietspace:message");
        when(userQueryPort.getUserSummary(userId)).thenReturn(Optional.of(new UserSummaryDTO(userId, "testuser", "Test User", null, null)));

        // When
        Reaction result = reactionMapper.reactionRequestToEntity(reactionRequest);

        // Then
        assertThat(result).isNotNull();
        assertThat(result.getContentType()).isEqualTo("urn:quietspace:message");

        verify(userQueryPort).getUserSummary(userId);
    }

    @Test
    void reactionEntityToResponse_shouldHandleAllReactionTypes() {
        // Test all reaction kinds in response
        String[] reactionTypes = {"like", "dislike", "celebrate"};
        
        for (String type : reactionTypes) {
            // Given
            reaction.setReactionType(type);

            // When
            ReactionResponse result = reactionMapper.reactionEntityToResponse(reaction);

            // Then
            assertThat(result).isNotNull();
            assertThat(result.getReactionType()).isEqualTo(type);
        }
    }

    @Test
    void reactionEntityToResponse_shouldHandleNullUsername() {
        // Given
        reaction.setUsername(null);

        // When
        ReactionResponse result = reactionMapper.reactionEntityToResponse(reaction);

        // Then
        assertThat(result).isNotNull();
        assertThat(result.getUsername()).isNull();
    }

    @Test
    void reactionEntityToResponse_shouldHandleEmptyUsername() {
        // Given
        reaction.setUsername("");

        // When
        ReactionResponse result = reactionMapper.reactionEntityToResponse(reaction);

        // Then
        assertThat(result).isNotNull();
        assertThat(result.getUsername()).isEmpty();
    }
}

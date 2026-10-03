package dev.thural.quietspace.domain.reaction;

import dev.thural.quietspace.domain.reaction.dto.ReactionRequest;
import dev.thural.quietspace.domain.reaction.dto.ReactionResponse;
import org.springframework.data.domain.Page;

import java.util.Optional;
import java.util.UUID;

public interface ReactionService {

    void handleReaction(ReactionRequest reaction);

    Optional<ReactionResponse> getUserReactionByContentId(UUID contentId);

    Page<ReactionResponse> getReactionsByContentIdAndReactionType(UUID contentId, String reactionType, Integer pageNumber, Integer pageSize);

    Integer countByContentIdAndReactionType(UUID contentId, String reactionType);

    Page<ReactionResponse> getReactionsByContentIdAndContentType(UUID contentId, String type, Integer pageNumber, Integer pageSize);

    Page<ReactionResponse> getReactionsByUserIdAndContentType(UUID userId, String contentType, Integer pageNumber, Integer pageSize);

    void addReaction(ReactionRequest reaction);

    void removeReaction(UUID reactionId);

}

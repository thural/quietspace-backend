package dev.thural.quietspace.domain.reaction.api.dto;


import java.util.UUID;

/**
 * Public read-model contract of the reaction domain for cross-domain consumers.
 *
 * <p>Own-aggregate snapshot. Engagement rollups (like/dislike counts on posts
 * and comments) are served via {@code ReactionQueryPort}.</p>
 */
public record ReactionSummaryDTO(
        UUID id,
        UUID userId,
        String username,
        UUID contentId,
        String contentType,
        String reactionType
) {
}

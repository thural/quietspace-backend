package dev.thural.quietspace.domain.user.auth.dto;

/**
 * Authentication response payload. Immutable snapshot; nullable fields are
 * allowed for rejected refresh responses carrying only a message.
 */
public record AuthResponse(
        String accessToken,
        String refreshToken,
        String refreshTokenId,
        String userId,
        String message
) {
}

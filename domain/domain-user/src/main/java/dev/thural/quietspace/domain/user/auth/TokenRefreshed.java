package dev.thural.quietspace.domain.user.auth;

import java.util.Objects;

public record TokenRefreshed(
        String accessToken,
        String refreshToken,
        String refreshTokenId,
        String userId
) implements TokenRefreshResult {

    public TokenRefreshed {
        requireText(accessToken, "accessToken");
        requireText(refreshToken, "refreshToken");
        requireText(refreshTokenId, "refreshTokenId");
        requireText(userId, "userId");
    }

    private static void requireText(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
    }
}

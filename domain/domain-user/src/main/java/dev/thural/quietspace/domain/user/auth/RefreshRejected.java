package dev.thural.quietspace.domain.user.auth;

import java.util.Objects;

public record RefreshRejected(RejectionReason reason) implements TokenRefreshResult {

    public RefreshRejected {
        Objects.requireNonNull(reason, "reason must not be null");
    }
}

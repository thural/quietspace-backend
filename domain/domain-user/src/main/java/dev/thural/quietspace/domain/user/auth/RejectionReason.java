package dev.thural.quietspace.domain.user.auth;

/**
 * Internal reason for rejecting a token refresh. Never exposed directly to
 * clients; controllers map every reason to a generic response.
 */
public enum RejectionReason {
    MISSING_HEADER,
    BLACKLISTED,
    INVALID,
    EXPIRED,
    REPLAY_DETECTED
}

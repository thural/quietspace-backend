package dev.thural.quietspace.domain.user.auth;

import java.util.Objects;

/**
 * Explicit outcome of a refresh-token operation. Expected failures are data,
 * not partial response objects or control-flow exceptions.
 */
public sealed interface TokenRefreshResult permits TokenRefreshed, RefreshRejected {
}

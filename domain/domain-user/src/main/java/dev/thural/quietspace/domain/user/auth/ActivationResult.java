package dev.thural.quietspace.domain.user.auth;

/**
 * Explicit outcome of an account-activation operation. Expected failures are
 * represented as data instead of control-flow exceptions.
 */
public sealed interface ActivationResult
        permits Activated, Expired, AlreadyActivated, InvalidToken, ActivationResent {
}

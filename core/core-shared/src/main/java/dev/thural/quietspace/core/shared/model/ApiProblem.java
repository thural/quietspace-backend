package dev.thural.quietspace.core.shared.model;

import java.time.LocalDateTime;

/**
 * Closed set of immutable API error bodies returned by the REST exception
 * handler. Every variant exposes the same envelope fields ({@code timestamp},
 * {@code status}, {@code code}, {@code message}); variants may carry additional
 * typed detail.
 */
public sealed interface ApiProblem
        permits ValidationProblem, AuthProblem, NotFoundProblem, ConflictProblem, InternalProblem {

    LocalDateTime timestamp();

    int status();

    String code();

    String message();
}

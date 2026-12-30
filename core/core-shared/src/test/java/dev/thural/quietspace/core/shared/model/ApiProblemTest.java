package dev.thural.quietspace.core.shared.model;

import org.junit.jupiter.api.Test;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.params.provider.Arguments.arguments;

class ApiProblemTest {

    private static final LocalDateTime TIMESTAMP = LocalDateTime.of(2026, 12, 30, 12, 0);

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void validationProblem_givenErrors_shouldStoreEnvelopeAndDefensiveCopy() {
        var errors = new ArrayList<>(List.of(new FieldValidationError("username", "must not be blank")));

        var problem = new ValidationProblem(TIMESTAMP, 400, "VALIDATION_ERROR", "Validation failed", errors);
        errors.clear();

        assertThat(problem.timestamp()).isEqualTo(TIMESTAMP);
        assertThat(problem.status()).isEqualTo(400);
        assertThat(problem.code()).isEqualTo("VALIDATION_ERROR");
        assertThat(problem.message()).isEqualTo("Validation failed");
        assertThat(problem.errors()).containsExactly(new FieldValidationError("username", "must not be blank"));
    }

    @Test
    void validationProblem_givenNullErrors_shouldUseEmptyList() {
        var problem = new ValidationProblem(TIMESTAMP, 400, "VALIDATION_ERROR", "Validation failed", null);

        assertThat(problem.errors()).isEmpty();
    }

    @Test
    void validationProblemOf_shouldCreateDefaultEnvelope() {
        var problem = ValidationProblem.of("invalid token");

        assertThat(problem.timestamp()).isNotNull();
        assertThat(problem.status()).isEqualTo(400);
        assertThat(problem.code()).isEqualTo("VALIDATION_ERROR");
        assertThat(problem.message()).isEqualTo("invalid token");
        assertThat(problem.errors()).isEmpty();
    }

    @Test
    void authProblem_shouldExposeEnvelopeFields() {
        var problem = new AuthProblem(TIMESTAMP, 401, "UNAUTHORIZED", "Authentication failed");

        assertThat(problem.timestamp()).isEqualTo(TIMESTAMP);
        assertThat(problem.status()).isEqualTo(401);
        assertThat(problem.code()).isEqualTo("UNAUTHORIZED");
        assertThat(problem.message()).isEqualTo("Authentication failed");
    }

    @Test
    void notFoundProblem_shouldExposeEnvelopeFields() {
        var problem = new NotFoundProblem(TIMESTAMP, 404, "NOT_FOUND", "Resource not found");

        assertThat(problem.timestamp()).isEqualTo(TIMESTAMP);
        assertThat(problem.status()).isEqualTo(404);
        assertThat(problem.code()).isEqualTo("NOT_FOUND");
        assertThat(problem.message()).isEqualTo("Resource not found");
    }

    @Test
    void conflictProblem_shouldExposeEnvelopeFields() {
        var problem = new ConflictProblem(TIMESTAMP, 409, "CONFLICT", "Data integrity conflict");

        assertThat(problem.timestamp()).isEqualTo(TIMESTAMP);
        assertThat(problem.status()).isEqualTo(409);
        assertThat(problem.code()).isEqualTo("CONFLICT");
        assertThat(problem.message()).isEqualTo("Data integrity conflict");
    }

    @Test
    void internalProblem_shouldExposeEnvelopeFields() {
        var problem = new InternalProblem(TIMESTAMP, 500, "INTERNAL_ERROR", "Internal server error");

        assertThat(problem.timestamp()).isEqualTo(TIMESTAMP);
        assertThat(problem.status()).isEqualTo(500);
        assertThat(problem.code()).isEqualTo("INTERNAL_ERROR");
        assertThat(problem.message()).isEqualTo("Internal server error");
    }

    @ParameterizedTest
    @MethodSource("invalidEnvelopeCases")
    void records_givenInvalidEnvelope_shouldThrow(String description, ThrowingCallable construction, Class<? extends RuntimeException> expectedType) {
        assertThatThrownBy(construction)
                .as(description)
                .isInstanceOf(expectedType);
    }

    @ParameterizedTest
    @MethodSource("problems")
    void serialization_shouldEmitConsistentEnvelopeForEveryVariant(ApiProblem problem, int expectedStatus, String expectedCode) throws Exception {
        JsonNode json = objectMapper.readTree(objectMapper.writeValueAsString(problem));

        assertThat(json.get("timestamp").asString()).isEqualTo("2026-12-30T12:00:00");
        assertThat(json.get("status").asInt()).isEqualTo(expectedStatus);
        assertThat(json.get("code").asString()).isEqualTo(expectedCode);
        assertThat(json.get("message").asString()).isNotBlank();
        assertThat(json.has("stackTrace")).isFalse();
        assertThat(json.has("data")).isFalse();
    }

    @Test
    void serialization_givenValidationProblem_shouldUseLegacyFieldErrorMaps() throws Exception {
        var problem = new ValidationProblem(
                TIMESTAMP,
                400,
                "VALIDATION_ERROR",
                "Validation failed",
                List.of(new FieldValidationError("username", "must not be blank"))
        );

        JsonNode json = objectMapper.readTree(objectMapper.writeValueAsString(problem));

        assertThat(json.get("errors").get(0).get("username").asString()).isEqualTo("must not be blank");
    }

    static Stream<Arguments> problems() {
        return Stream.of(
                arguments(new ValidationProblem(TIMESTAMP, 400, "VALIDATION_ERROR", "Validation failed", List.of()), 400, "VALIDATION_ERROR"),
                arguments(new AuthProblem(TIMESTAMP, 401, "UNAUTHORIZED", "Authentication failed"), 401, "UNAUTHORIZED"),
                arguments(new NotFoundProblem(TIMESTAMP, 404, "NOT_FOUND", "Resource not found"), 404, "NOT_FOUND"),
                arguments(new ConflictProblem(TIMESTAMP, 409, "CONFLICT", "Data integrity conflict"), 409, "CONFLICT"),
                arguments(new InternalProblem(TIMESTAMP, 500, "INTERNAL_ERROR", "Internal server error"), 500, "INTERNAL_ERROR")
        );
    }

    static Stream<Arguments> invalidEnvelopeCases() {
        return Stream.of(
                arguments("null timestamp",
                        (ThrowingCallable) () -> new AuthProblem(null, 401, "UNAUTHORIZED", "failed"),
                        NullPointerException.class),
                arguments("non-error status",
                        (ThrowingCallable) () -> new NotFoundProblem(TIMESTAMP, 200, "NOT_FOUND", "missing"),
                        IllegalArgumentException.class),
                arguments("blank code",
                        (ThrowingCallable) () -> new ConflictProblem(TIMESTAMP, 409, " ", "conflict"),
                        IllegalArgumentException.class),
                arguments("blank message",
                        (ThrowingCallable) () -> new InternalProblem(TIMESTAMP, 500, "INTERNAL_ERROR", " "),
                        IllegalArgumentException.class),
                arguments("validation with null message",
                        (ThrowingCallable) () -> new ValidationProblem(TIMESTAMP, 400, "VALIDATION_ERROR", null, List.of()),
                        IllegalArgumentException.class)
        );
    }
}

package dev.thural.quietspace.core.web;

import dev.thural.quietspace.core.shared.exception.ActivationTokenException;
import dev.thural.quietspace.core.shared.exception.CustomDataNotFoundException;
import dev.thural.quietspace.core.shared.exception.CustomErrorException;
import dev.thural.quietspace.core.shared.exception.CustomParameterConstraintException;
import dev.thural.quietspace.core.shared.exception.ImageUploadException;
import dev.thural.quietspace.core.shared.exception.OperationNotPermittedException;
import dev.thural.quietspace.core.shared.exception.UnauthenticatedException;
import dev.thural.quietspace.core.shared.exception.UnauthorizedException;
import dev.thural.quietspace.core.shared.exception.UnsupportedImageTypeException;
import dev.thural.quietspace.core.shared.exception.UserNotFoundException;
import dev.thural.quietspace.core.shared.model.ApiProblem;
import dev.thural.quietspace.core.shared.model.AuthProblem;
import dev.thural.quietspace.core.shared.model.ConflictProblem;
import dev.thural.quietspace.core.shared.model.FieldValidationError;
import dev.thural.quietspace.core.shared.model.InternalProblem;
import dev.thural.quietspace.core.shared.model.NotFoundProblem;
import dev.thural.quietspace.core.shared.model.ValidationProblem;
import io.jsonwebtoken.JwtException;
import jakarta.mail.MessagingException;
import jakarta.persistence.EntityNotFoundException;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Validation;
import jakarta.validation.constraints.NotBlank;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.core.MethodParameter;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.transaction.TransactionSystemException;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;

import java.lang.reflect.Method;
import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @ParameterizedTest
    @MethodSource("mappedExceptions")
    void handle_givenException_shouldMapToExpectedProblem(
            Exception exception,
            Class<? extends ApiProblem> expectedType,
            int expectedStatus,
            String expectedCode
    ) {
        ResponseEntity<ApiProblem> response = handler.handle(exception);

        assertThat(response.getStatusCode().value()).isEqualTo(expectedStatus);
        assertThat(response.getBody()).isInstanceOf(expectedType);
        ApiProblem problem = response.getBody();
        assertThat(problem.status()).isEqualTo(expectedStatus);
        assertThat(problem.code()).isEqualTo(expectedCode);
        assertThat(problem.message()).isNotBlank();
        assertThat(problem.timestamp()).isNotNull();
    }

    @Test
    void handle_givenMethodArgumentNotValidException_shouldReturnValidationProblemWithFieldErrors() {
        ResponseEntity<ApiProblem> response = handler.handle(argumentNotValidException());

        assertThat(response.getStatusCode().value()).isEqualTo(400);
        assertThat(response.getBody()).isInstanceOfSatisfying(ValidationProblem.class, problem -> {
            assertThat(problem.code()).isEqualTo("VALIDATION_ERROR");
            assertThat(problem.message()).isEqualTo("Validation failed");
            assertThat(problem.errors()).containsExactlyInAnyOrder(
                    new FieldValidationError("username", "must not be blank"),
                    new FieldValidationError("email", "must be a well-formed email address")
            );
        });
    }

    @Test
    void handle_givenTransactionSystemExceptionWithConstraintViolation_shouldReturnValidationProblemWithFieldErrors() {
        ResponseEntity<ApiProblem> response = handler.handle(transactionConstraintViolation());

        assertThat(response.getStatusCode().value()).isEqualTo(400);
        assertThat(response.getBody()).isInstanceOfSatisfying(ValidationProblem.class, problem -> {
            assertThat(problem.code()).isEqualTo("VALIDATION_ERROR");
            assertThat(problem.errors()).containsExactly(
                    new FieldValidationError("username", "must not be blank"));
        });
    }

    @Test
    void handle_givenTransactionSystemExceptionWithoutViolation_shouldReturnEmptyValidationProblem() {
        ResponseEntity<ApiProblem> response = handler.handle(new TransactionSystemException("transaction failed"));

        assertThat(response.getStatusCode().value()).isEqualTo(400);
        assertThat(response.getBody()).isInstanceOfSatisfying(ValidationProblem.class, problem -> {
            assertThat(problem.code()).isEqualTo("VALIDATION_ERROR");
            assertThat(problem.message()).isEqualTo("Request validation failed");
            assertThat(problem.errors()).isEmpty();
        });
    }

    @Test
    void handle_givenCustomErrorExceptionWithData_shouldPreserveFieldErrors() {
        var errors = List.of(new FieldValidationError("username", "must not be blank"));
        var exception = new CustomErrorException(HttpStatus.BAD_REQUEST, "bad request", errors);

        ResponseEntity<ApiProblem> response = handler.handle(exception);

        assertThat(response.getStatusCode().value()).isEqualTo(400);
        assertThat(response.getBody()).isInstanceOfSatisfying(ValidationProblem.class, problem -> {
            assertThat(problem.message()).isEqualTo("bad request");
            assertThat(problem.errors()).isEqualTo(errors);
        });
    }

    @Test
    void handle_givenDataIntegrityViolationException_shouldNotLeakDatabaseDetails() {
        var exception = new DataIntegrityViolationException("duplicate key value violates unique constraint");

        ApiProblem problem = handler.handle(exception).getBody();

        assertThat(problem).isInstanceOf(ConflictProblem.class);
        assertThat(problem.message()).isEqualTo("Data integrity conflict");
    }

    @Test
    void handle_givenMessagingException_shouldNotLeakMailDetails() {
        var exception = new MessagingException("smtp credentials rejected");

        ApiProblem problem = handler.handle(exception).getBody();

        assertThat(problem).isInstanceOf(InternalProblem.class);
        assertThat(problem.message()).isEqualTo("Email delivery failed");
    }

    @Test
    void toProblem_givenUnknownException_shouldReturnGenericInternalProblem() {
        ApiProblem problem = GlobalExceptionHandler.toProblem(new IllegalStateException("sensitive detail"));

        assertThat(problem).isInstanceOf(InternalProblem.class);
        assertThat(problem.status()).isEqualTo(500);
        assertThat(problem.code()).isEqualTo("INTERNAL_ERROR");
        assertThat(problem.message()).isEqualTo("An unexpected internal error occurred");
    }

    private MethodArgumentNotValidException argumentNotValidException() {
        var bindingResult = new BeanPropertyBindingResult(new Object(), "request");
        bindingResult.addError(new FieldError("request", "username", "must not be blank"));
        bindingResult.addError(new FieldError("request", "email", "must be a well-formed email address"));
        try {
            Method method = GlobalExceptionHandlerTest.class.getDeclaredMethod("sampleEndpoint", String.class);
            return new MethodArgumentNotValidException(new MethodParameter(method, 0), bindingResult);
        } catch (NoSuchMethodException e) {
            throw new AssertionError(e);
        }
    }

    private TransactionSystemException transactionConstraintViolation() {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var violations = factory.getValidator().validate(new InvalidRequest(""));
            var violationException = new ConstraintViolationException(violations);
            return new TransactionSystemException("transaction failed", violationException);
        }
    }

    @SuppressWarnings("unused")
    private void sampleEndpoint(String request) {
    }

    private record InvalidRequest(@NotBlank(message = "must not be blank") String username) {
    }

    static Stream<Arguments> mappedExceptions() {
        return Stream.of(
                arguments(new JwtException("bad token"), AuthProblem.class, 401, "UNAUTHORIZED"),
                arguments(new EntityNotFoundException("Post not found"), NotFoundProblem.class, 404, "NOT_FOUND"),
                arguments(new UserNotFoundException(), NotFoundProblem.class, 404, "NOT_FOUND"),
                arguments(new DataIntegrityViolationException("constraint"), ConflictProblem.class, 409, "CONFLICT"),
                arguments(new UsernameNotFoundException("missing"), AuthProblem.class, 401, "UNAUTHORIZED"),
                arguments(new BadCredentialsException("bad credentials"), AuthProblem.class, 401, "UNAUTHORIZED"),
                arguments(new UnauthorizedException("session expired"), AuthProblem.class, 401, "UNAUTHORIZED"),
                arguments(new UnauthenticatedException("no principal"), AuthProblem.class, 401, "UNAUTHORIZED"),
                arguments(new AccessDeniedException("forbidden"), AuthProblem.class, 403, "FORBIDDEN"),
                arguments(new OperationNotPermittedException("denied"), AuthProblem.class, 403, "FORBIDDEN"),
                arguments(new CustomDataNotFoundException("missing data"), NotFoundProblem.class, 404, "NOT_FOUND"),
                arguments(new CustomParameterConstraintException("invalid param"), ValidationProblem.class, 400, "VALIDATION_ERROR"),
                arguments(new ActivationTokenException("bad activation"), ValidationProblem.class, 400, "VALIDATION_ERROR"),
                arguments(new ImageUploadException("upload failed"), ValidationProblem.class, 400, "VALIDATION_ERROR"),
                arguments(new UnsupportedImageTypeException("unsupported"), ValidationProblem.class, 400, "VALIDATION_ERROR"),
                arguments(new MessagingException("smtp failure"), InternalProblem.class, 500, "INTERNAL_ERROR"),
                arguments(new CustomErrorException(HttpStatus.BAD_REQUEST, "bad input"), ValidationProblem.class, 400, "VALIDATION_ERROR"),
                arguments(new CustomErrorException(HttpStatus.UNAUTHORIZED, "auth failed"), AuthProblem.class, 401, "UNAUTHORIZED"),
                arguments(new CustomErrorException(HttpStatus.FORBIDDEN, "forbidden"), AuthProblem.class, 403, "FORBIDDEN"),
                arguments(new CustomErrorException(HttpStatus.NOT_FOUND, "missing"), NotFoundProblem.class, 404, "NOT_FOUND"),
                arguments(new CustomErrorException(HttpStatus.CONFLICT, "conflict"), ConflictProblem.class, 409, "CONFLICT"),
                arguments(new CustomErrorException("boom"), InternalProblem.class, 500, "INTERNAL_ERROR"),
                arguments(new CustomErrorException(), InternalProblem.class, 500, "INTERNAL_ERROR")
        );
    }
}

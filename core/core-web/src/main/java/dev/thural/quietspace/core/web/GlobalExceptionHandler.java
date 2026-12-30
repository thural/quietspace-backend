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
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.transaction.TransactionSystemException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;

import java.time.LocalDateTime;
import java.util.List;

@ControllerAdvice
public class GlobalExceptionHandler {

    private static final String VALIDATION_ERROR = "VALIDATION_ERROR";
    private static final String AUTHENTICATION_ERROR = "UNAUTHORIZED";
    private static final String FORBIDDEN = "FORBIDDEN";
    private static final String NOT_FOUND = "NOT_FOUND";
    private static final String CONFLICT = "CONFLICT";
    private static final String INTERNAL_ERROR = "INTERNAL_ERROR";

    @ExceptionHandler({
            JwtException.class,
            EntityNotFoundException.class,
            TransactionSystemException.class,
            MethodArgumentNotValidException.class,
            DataIntegrityViolationException.class,
            UsernameNotFoundException.class,
            BadCredentialsException.class,
            UnauthorizedException.class,
            UnauthenticatedException.class,
            OperationNotPermittedException.class,
            AccessDeniedException.class,
            CustomDataNotFoundException.class,
            UserNotFoundException.class,
            CustomParameterConstraintException.class,
            CustomErrorException.class,
            ActivationTokenException.class,
            MessagingException.class,
            ImageUploadException.class,
            UnsupportedImageTypeException.class
    })
    public ResponseEntity<ApiProblem> handle(Exception exception) {
        ApiProblem problem = toProblem(exception);
        return ResponseEntity.status(problem.status()).body(problem);
    }

    static ApiProblem toProblem(Exception exception) {
        LocalDateTime timestamp = LocalDateTime.now();
        return switch (exception) {
            case MethodArgumentNotValidException e -> ValidationProblem.of(
                    "Validation failed",
                    e.getFieldErrors().stream()
                            .map(fieldError -> new FieldValidationError(
                                    fieldOrRequest(fieldError.getField()),
                                    fieldError.getDefaultMessage()))
                            .toList()
            );
            case TransactionSystemException e -> {
                List<FieldValidationError> errors = constraintViolations(e);
                yield ValidationProblem.of(
                        errors.isEmpty() ? "Request validation failed" : "Validation failed",
                        errors
                );
            }
            case UserNotFoundException e -> new NotFoundProblem(
                    timestamp, HttpStatus.NOT_FOUND.value(), NOT_FOUND,
                    messageOr(e, "User not found"));
            case EntityNotFoundException e -> new NotFoundProblem(
                    timestamp, HttpStatus.NOT_FOUND.value(), NOT_FOUND,
                    messageOr(e, "Resource not found"));
            case JwtException e -> new AuthProblem(
                    timestamp, HttpStatus.UNAUTHORIZED.value(), AUTHENTICATION_ERROR,
                    messageOr(e, "Invalid or expired token"));
            case UsernameNotFoundException e -> new AuthProblem(
                    timestamp, HttpStatus.UNAUTHORIZED.value(), AUTHENTICATION_ERROR,
                    messageOr(e, "Authentication failed"));
            case BadCredentialsException e -> new AuthProblem(
                    timestamp, HttpStatus.UNAUTHORIZED.value(), AUTHENTICATION_ERROR,
                    messageOr(e, "Authentication failed"));
            case UnauthorizedException e -> new AuthProblem(
                    timestamp, HttpStatus.UNAUTHORIZED.value(), AUTHENTICATION_ERROR,
                    messageOr(e, "Authentication failed"));
            case UnauthenticatedException e -> new AuthProblem(
                    timestamp, HttpStatus.UNAUTHORIZED.value(), AUTHENTICATION_ERROR,
                    messageOr(e, "Authentication failed"));
            case AccessDeniedException e -> new AuthProblem(
                    timestamp, HttpStatus.FORBIDDEN.value(), FORBIDDEN,
                    messageOr(e, "Access denied"));
            case OperationNotPermittedException e -> new AuthProblem(
                    timestamp, HttpStatus.FORBIDDEN.value(), FORBIDDEN,
                    messageOr(e, "Operation not permitted"));
            case DataIntegrityViolationException e -> new ConflictProblem(
                    timestamp, HttpStatus.CONFLICT.value(), CONFLICT,
                    "Data integrity conflict");
            case CustomDataNotFoundException e -> new NotFoundProblem(
                    timestamp, HttpStatus.NOT_FOUND.value(), NOT_FOUND,
                    messageOr(e, "Resource not found"));
            case CustomParameterConstraintException e -> ValidationProblem.of(
                    messageOr(e, "Invalid request parameter"));
            case CustomErrorException e -> fromCustomError(timestamp, e);
            case ActivationTokenException e -> ValidationProblem.of(
                    messageOr(e, "Invalid activation token"));
            case MessagingException e -> new InternalProblem(
                    timestamp, HttpStatus.INTERNAL_SERVER_ERROR.value(), INTERNAL_ERROR,
                    "Email delivery failed");
            case ImageUploadException e -> ValidationProblem.of(
                    messageOr(e, "Image upload failed"));
            case UnsupportedImageTypeException e -> ValidationProblem.of(
                    messageOr(e, "Unsupported image type"));
            default -> new InternalProblem(
                    timestamp, HttpStatus.INTERNAL_SERVER_ERROR.value(), INTERNAL_ERROR,
                    "An unexpected internal error occurred");
        };
    }

    private static ApiProblem fromCustomError(LocalDateTime timestamp, CustomErrorException exception) {
        int status = exception.getStatus() == null ? HttpStatus.INTERNAL_SERVER_ERROR.value()
                : exception.getStatus().value();
        if (status < 400 || status > 599) {
            status = HttpStatus.INTERNAL_SERVER_ERROR.value();
        }
        String fallback = status >= 500 ? "Internal server error" : "Request failed";
        String message = messageOr(exception, fallback);
        List<FieldValidationError> errors = exception.getData() == null
                ? List.of()
                : exception.getData();
        return switch (status) {
            case 400, 422 -> new ValidationProblem(
                    timestamp, status, VALIDATION_ERROR, message, errors);
            case 401 -> new AuthProblem(timestamp, status, AUTHENTICATION_ERROR, message);
            case 403 -> new AuthProblem(timestamp, status, FORBIDDEN, message);
            case 404 -> new NotFoundProblem(timestamp, status, NOT_FOUND, message);
            case 409 -> new ConflictProblem(timestamp, status, CONFLICT, message);
            default -> new InternalProblem(timestamp, status, INTERNAL_ERROR, message);
        };
    }

    private static List<FieldValidationError> constraintViolations(Throwable throwable) {
        Throwable current = throwable;
        while (current != null) {
            if (current instanceof ConstraintViolationException violationException) {
                return violationException.getConstraintViolations().stream()
                        .map(violation -> new FieldValidationError(
                                fieldOrRequest(violation.getPropertyPath() == null
                                        ? null
                                        : violation.getPropertyPath().toString()),
                                violation.getMessage()))
                        .toList();
            }
            current = current.getCause();
        }
        return List.of();
    }

    private static String fieldOrRequest(String field) {
        return field == null || field.isBlank() ? "request" : field;
    }

    private static String messageOr(Throwable exception, String fallback) {
        String message = exception.getMessage();
        return message == null || message.isBlank() ? fallback : message;
    }
}

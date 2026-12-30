package dev.thural.quietspace.core.shared.exception;

import dev.thural.quietspace.core.shared.model.FieldValidationError;
import lombok.Getter;
import lombok.Setter;
import org.springframework.http.HttpStatus;

import java.util.List;

@Getter
@Setter
public class CustomErrorException extends RuntimeException {
    private HttpStatus status = null;
    private List<FieldValidationError> data = null;

    public CustomErrorException() {
        super();
    }

    public CustomErrorException(String message) {
        super(message);
        this.status = HttpStatus.INTERNAL_SERVER_ERROR;
    }

    public CustomErrorException(HttpStatus status, String message) {
        this(message);
        this.status = status;
    }

    public CustomErrorException(HttpStatus status, String message, List<FieldValidationError> data) {
        this(status, message);
        this.data = data;
    }
}

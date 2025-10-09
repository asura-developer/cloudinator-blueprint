package istad.co.identity.config.globalException;

import istad.co.identity.base.BasedError;
import istad.co.identity.base.BasedResponse;
import istad.co.identity.util.exception.BadRequestException;
import istad.co.identity.util.exception.ConflictException;
import istad.co.identity.util.exception.NotFoundException;
import istad.co.identity.util.exception.UnauthorizedException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.HashMap;
import java.util.Map;

@RestControllerAdvice
@Slf4j
public class GlobalExceptionHandler {

    @ExceptionHandler(BadRequestException.class)
    public ResponseEntity<BasedResponse<?>> handleBadRequest(BadRequestException ex) {
        log.error("Bad request: {}", ex.getMessage());
        BasedError<String> error = BasedError.<String>builder()
                .code("BAD_REQUEST")
                .description(ex.getMessage())
                .build();
        return ResponseEntity.badRequest()
                .body(new BasedResponse<>().setErrors(error));
    }

    @ExceptionHandler(NotFoundException.class)
    public ResponseEntity<BasedResponse<?>> handleNotFound(NotFoundException ex) {
        BasedError<String> error = BasedError.<String>builder()
                .code("NOT_FOUND")
                .description(ex.getMessage())
                .build();
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(new BasedResponse<>().setErrors(error));
    }

    @ExceptionHandler(ConflictException.class)
    public ResponseEntity<BasedResponse<?>> handleConflict(ConflictException ex) {
        BasedError<String> error = BasedError.<String>builder()
                .code("CONFLICT")
                .description(ex.getMessage())
                .build();
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(new BasedResponse<>().setErrors(error));
    }

    @ExceptionHandler(UnauthorizedException.class)
    public ResponseEntity<BasedResponse<?>> handleUnauthorized(UnauthorizedException ex) {
        BasedError<String> error = BasedError.<String>builder()
                .code("UNAUTHORIZED")
                .description(ex.getMessage())
                .build();
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(new BasedResponse<>().setErrors(error));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<BasedResponse<?>> handleValidation(MethodArgumentNotValidException ex) {
        Map<String, String> errors = new HashMap<>();
        ex.getBindingResult().getFieldErrors().forEach(error ->
                errors.put(error.getField(), error.getDefaultMessage())
        );
        BasedError<Map<String, String>> error = BasedError.<Map<String, String>>builder()
                .code("VALIDATION_ERROR")
                .description(errors)
                .build();
        return ResponseEntity.badRequest()
                .body(new BasedResponse<>().setErrors(error));
    }
}


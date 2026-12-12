package foodrescuetn4das_i2.volunteer.controllers;

import foodrescuetn4das_i2.volunteer.services.DomainConflictException;
import foodrescuetn4das_i2.volunteer.services.DomainNotFoundException;
import jakarta.validation.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;

import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

@RestControllerAdvice
public class ApiExceptionHandler {

    @ExceptionHandler(DomainNotFoundException.class)
    ResponseEntity<Map<String, Object>> handleNotFound(DomainNotFoundException exception) {
        return response(HttpStatus.NOT_FOUND, exception.getMessage());
    }

    @ExceptionHandler({
            DomainConflictException.class,
            DataIntegrityViolationException.class
    })
    ResponseEntity<Map<String, Object>> handleConflict(RuntimeException exception) {
        String message = exception instanceof DomainConflictException
                ? exception.getMessage()
                : "The request conflicts with an existing resource";
        return response(HttpStatus.CONFLICT, message);
    }

    @ExceptionHandler({
            MethodArgumentNotValidException.class,
            HandlerMethodValidationException.class,
            ConstraintViolationException.class,
            IllegalArgumentException.class
    })
    ResponseEntity<Map<String, Object>> handleBadRequest(Exception exception) {
        String message = exception instanceof IllegalArgumentException
                ? exception.getMessage()
                : "The request contains invalid values";
        return response(HttpStatus.BAD_REQUEST, message);
    }

    private static ResponseEntity<Map<String, Object>> response(HttpStatus status, String message) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("timestamp", OffsetDateTime.now());
        body.put("status", status.value());
        body.put("error", status.getReasonPhrase());
        body.put("message", message);
        return ResponseEntity.status(status).body(body);
    }
}

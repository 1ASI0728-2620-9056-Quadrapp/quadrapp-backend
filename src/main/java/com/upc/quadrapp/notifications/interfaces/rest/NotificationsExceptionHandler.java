package com.upc.quadrapp.notifications.interfaces.rest;

import com.upc.quadrapp.notifications.domain.model.exceptions.DuplicateAlertSubscriptionException;
import com.upc.quadrapp.notifications.domain.model.exceptions.NotificationNotFoundException;
import com.upc.quadrapp.notifications.domain.model.valueobjects.InvalidAlertSubscriptionException;
import com.upc.quadrapp.notifications.domain.model.valueobjects.InvalidNotificationRuleException;
import com.fasterxml.jackson.annotation.JsonInclude;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Errors of the Notifications API; validation errors name each field in {@code errors}. */
@RestControllerAdvice(basePackages = "com.upc.quadrapp.notifications.interfaces.rest")
public class NotificationsExceptionHandler {

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record ApiError(Instant timestamp, int status, String message, Map<String, List<String>> errors) {}

    @ExceptionHandler(InvalidAlertSubscriptionException.class)
    public ResponseEntity<ApiError> invalidSubscription(InvalidAlertSubscriptionException exception) {
        return error(HttpStatus.BAD_REQUEST, exception.getMessage(), Map.of(exception.field(), List.of(exception.getMessage())));
    }

    @ExceptionHandler(InvalidNotificationRuleException.class)
    public ResponseEntity<ApiError> invalidRule(InvalidNotificationRuleException exception) {
        return error(HttpStatus.BAD_REQUEST, exception.getMessage(), Map.of(exception.field(), List.of(exception.getMessage())));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiError> invalidBody(MethodArgumentNotValidException exception) {
        Map<String, List<String>> errors = new TreeMap<>();
        exception.getBindingResult().getFieldErrors().forEach(error -> errors
                .computeIfAbsent(error.getField(), field -> new java.util.ArrayList<>())
                .add(error.getDefaultMessage()));
        return error(HttpStatus.BAD_REQUEST, "The request has invalid fields.", errors);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiError> unreadable() {
        return error(HttpStatus.BAD_REQUEST, "The request body is not valid JSON for this operation.", null);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ApiError> invalidArgument(IllegalArgumentException exception) {
        return error(HttpStatus.BAD_REQUEST, exception.getMessage(), null);
    }

    @ExceptionHandler(NotificationNotFoundException.class)
    public ResponseEntity<ApiError> notFound(NotificationNotFoundException exception) {
        return error(HttpStatus.NOT_FOUND, exception.getMessage(), null);
    }

    @ExceptionHandler(DuplicateAlertSubscriptionException.class)
    public ResponseEntity<ApiError> duplicate(DuplicateAlertSubscriptionException exception) {
        return error(HttpStatus.CONFLICT, exception.getMessage(), Map.of("slot", List.of("duplicate")));
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ApiError> conflict() {
        return error(HttpStatus.CONFLICT, "The requested data conflicts with existing records.", Map.of("slot", List.of("duplicate")));
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ApiError> accessDenied() {
        return error(HttpStatus.FORBIDDEN, "You do not have permission for this operation.", null);
    }

    private ResponseEntity<ApiError> error(HttpStatus status, String message, Map<String, List<String>> errors) {
        return ResponseEntity.status(status).body(new ApiError(Instant.now(), status.value(), message, errors));
    }
}

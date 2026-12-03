package com.upc.quadrapp.analytics.interfaces.rest;

import com.upc.quadrapp.analytics.domain.model.exceptions.AnalyticsNotFoundException;
import com.upc.quadrapp.analytics.domain.model.exceptions.ReportFormatNotAvailableException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.time.Instant;

@RestControllerAdvice(basePackages = "com.upc.quadrapp.analytics.interfaces.rest")
public class AnalyticsExceptionHandler {

    public record ApiError(Instant timestamp, int status, String message) {}

    @ExceptionHandler(AnalyticsNotFoundException.class)
    public ResponseEntity<ApiError> notFound(AnalyticsNotFoundException exception) {
        return error(HttpStatus.NOT_FOUND, exception.getMessage());
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ApiError> invalidArgument(IllegalArgumentException exception) {
        return error(HttpStatus.BAD_REQUEST, exception.getMessage());
    }

    @ExceptionHandler(ReportFormatNotAvailableException.class)
    public ResponseEntity<ApiError> formatNotAvailable(ReportFormatNotAvailableException exception) {
        return error(HttpStatus.UNPROCESSABLE_CONTENT, exception.getMessage());
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiError> unreadableBody() {
        return error(HttpStatus.BAD_REQUEST, "The request body is not valid.");
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<ApiError> missingParameter(MissingServletRequestParameterException exception) {
        return error(HttpStatus.BAD_REQUEST, exception.getParameterName() + " is required.");
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiError> invalidParameter(MethodArgumentTypeMismatchException exception) {
        return error(HttpStatus.BAD_REQUEST, exception.getName() + " is not valid.");
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ApiError> accessDenied() {
        return error(HttpStatus.FORBIDDEN, "You do not have permission for this operation.");
    }

    private ResponseEntity<ApiError> error(HttpStatus status, String message) {
        return ResponseEntity.status(status).body(new ApiError(Instant.now(), status.value(), message));
    }
}

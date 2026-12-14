package com.example.assistant.error;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import com.example.assistant.analyzer.InvalidSpecificationException;
import com.example.assistant.evaluation.InvalidEvaluationReportException;
import com.example.assistant.execution.NoApprovedTestsException;
import com.example.assistant.project.ProjectHasNoEndpointsException;
import com.example.assistant.project.ProjectNotFoundException;
import com.example.assistant.testcase.InvalidReviewException;
import com.example.assistant.testcase.TestCaseNotFoundException;
import com.example.assistant.testcase.TestNotApprovableException;

import jakarta.servlet.http.HttpServletRequest;

/**
 * Turns every assistant API failure into the {@link ApiErrorResponse} shape so the dashboard can
 * show a readable message. Spring's default error body omits {@code message}.
 */
@RestControllerAdvice
public class ApiExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

    @ExceptionHandler(ProjectNotFoundException.class)
    public ResponseEntity<ApiErrorResponse> handleProjectNotFound(ProjectNotFoundException exception,
                                                                 HttpServletRequest request) {
        return build(HttpStatus.NOT_FOUND, exception.getMessage(), List.of(), request);
    }

    @ExceptionHandler(TestCaseNotFoundException.class)
    public ResponseEntity<ApiErrorResponse> handleTestCaseNotFound(TestCaseNotFoundException exception,
                                                                  HttpServletRequest request) {
        return build(HttpStatus.NOT_FOUND, exception.getMessage(), List.of(), request);
    }

    @ExceptionHandler({
            InvalidSpecificationException.class,
            InvalidReviewException.class,
            InvalidEvaluationReportException.class,
            NoApprovedTestsException.class,
            ProjectHasNoEndpointsException.class
    })
    public ResponseEntity<ApiErrorResponse> handleBadRequest(RuntimeException exception,
                                                            HttpServletRequest request) {
        return build(HttpStatus.BAD_REQUEST, exception.getMessage(), List.of(), request);
    }

    @ExceptionHandler(TestNotApprovableException.class)
    public ResponseEntity<ApiErrorResponse> handleNotApprovable(TestNotApprovableException exception,
                                                                HttpServletRequest request) {
        return build(HttpStatus.CONFLICT, exception.getMessage(), List.of(), request);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiErrorResponse> handleValidation(MethodArgumentNotValidException exception,
                                                             HttpServletRequest request) {
        List<String> details = exception.getBindingResult().getFieldErrors().stream()
                .map(error -> error.getField() + " " + error.getDefaultMessage())
                .toList();
        String message = details.isEmpty()
                ? "The request is missing required fields"
                : "Invalid request: " + String.join("; ", details);
        return build(HttpStatus.BAD_REQUEST, message, details, request);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiErrorResponse> handleUnreadableBody(HttpMessageNotReadableException exception,
                                                                HttpServletRequest request) {
        return build(HttpStatus.BAD_REQUEST,
                "The request body is not valid JSON for this endpoint. Check field names and enum values.",
                List.of(), request);
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiErrorResponse> handleTypeMismatch(MethodArgumentTypeMismatchException exception,
                                                              HttpServletRequest request) {
        return build(HttpStatus.BAD_REQUEST,
                "Parameter '" + exception.getName() + "' has an invalid value: "
                        + exception.getValue(),
                List.of(), request);
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ApiErrorResponse> handleUnsupportedMediaType(
            HttpMediaTypeNotSupportedException exception, HttpServletRequest request) {
        return build(HttpStatus.UNSUPPORTED_MEDIA_TYPE,
                "This endpoint expects Content-Type application/json.",
                List.of(), request);
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ApiErrorResponse> handleMethodNotSupported(
            HttpRequestMethodNotSupportedException exception, HttpServletRequest request) {
        return build(HttpStatus.METHOD_NOT_ALLOWED,
                "HTTP " + exception.getMethod() + " is not supported for " + request.getRequestURI(),
                List.of(), request);
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ApiErrorResponse> handleNoResource(NoResourceFoundException exception,
                                                             HttpServletRequest request) {
        return build(HttpStatus.NOT_FOUND,
                "No assistant endpoint matches " + request.getRequestURI(), List.of(), request);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiErrorResponse> handleUnexpected(Exception exception,
                                                             HttpServletRequest request) {
        log.error("Unhandled assistant API error on {} {}", request.getMethod(), request.getRequestURI(),
                exception);
        return build(HttpStatus.INTERNAL_SERVER_ERROR,
                "The assistant hit an unexpected error. Check the backend log for details.",
                List.of(defaultMessage(exception)), request);
    }

    private static String defaultMessage(Exception exception) {
        return exception.getMessage() == null ? exception.getClass().getSimpleName() : exception.getMessage();
    }

    private static ResponseEntity<ApiErrorResponse> build(HttpStatus status, String message,
                                                          List<String> details,
                                                          HttpServletRequest request) {
        List<String> safeDetails = details == null ? List.of() : new ArrayList<>(details);
        String safeMessage = message == null || message.isBlank() ? status.getReasonPhrase() : message;
        return ResponseEntity.status(status).body(new ApiErrorResponse(
                Instant.now(),
                status.value(),
                status.getReasonPhrase(),
                safeMessage,
                request.getRequestURI(),
                safeDetails));
    }
}

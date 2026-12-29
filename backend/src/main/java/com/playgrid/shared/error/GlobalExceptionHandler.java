package com.playgrid.shared.error;

import java.net.URI;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestControllerAdvice
public class GlobalExceptionHandler {
    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(ApiException.class)
    public ResponseEntity<ProblemDetail> handleApi(ApiException ex) {
        return build(ex.getStatus(), ex.getCode(), ex.getMessage(), null);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ProblemDetail> handleValidation(MethodArgumentNotValidException ex) {
        Map<String, String> fields = new LinkedHashMap<>();
        for (FieldError fe : ex.getBindingResult().getFieldErrors()) {
            fields.put(fe.getField(), fe.getDefaultMessage());
        }
        return build(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "Request validation failed", fields);
    }

    @ExceptionHandler({MethodArgumentTypeMismatchException.class, MissingServletRequestParameterException.class,
            IllegalArgumentException.class, java.time.format.DateTimeParseException.class,
            org.springframework.http.converter.HttpMessageNotReadableException.class})
    public ResponseEntity<ProblemDetail> handleBadParams(Exception ex) {
        String msg = ex instanceof org.springframework.http.converter.HttpMessageNotReadableException
                ? "Malformed JSON request body" : ex.getMessage();
        return build(HttpStatus.BAD_REQUEST, "INVALID_ARGUMENT", msg, null);
    }

    @ExceptionHandler(org.springframework.web.servlet.resource.NoResourceFoundException.class)
    public ResponseEntity<ProblemDetail> handleNotFound(org.springframework.web.servlet.resource.NoResourceFoundException ex) {
        return build(HttpStatus.NOT_FOUND, "NOT_FOUND", "Endpoint not found", null);
    }

    @ExceptionHandler(org.springframework.web.HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ProblemDetail> handleMethodNotAllowed(org.springframework.web.HttpRequestMethodNotSupportedException ex) {
        return build(HttpStatus.METHOD_NOT_ALLOWED, "METHOD_NOT_ALLOWED", "HTTP method not supported for this endpoint", null);
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ProblemDetail> handleAccessDenied(AccessDeniedException ex) {
        return build(HttpStatus.FORBIDDEN, "FORBIDDEN", "You do not have permission to perform this action", null);
    }

    @ExceptionHandler(OptimisticLockingFailureException.class)
    public ResponseEntity<ProblemDetail> handleOptimistic(OptimisticLockingFailureException ex) {
        return build(HttpStatus.CONFLICT, "CONCURRENT_MODIFICATION", "Resource was modified concurrently; please retry", null);
    }

    @ExceptionHandler(org.springframework.dao.DataAccessException.class)
    public ResponseEntity<ProblemDetail> handleDataAccess(org.springframework.dao.DataAccessException ex) {
        String msg = ex.getMostSpecificCause() != null ? ex.getMostSpecificCause().getMessage() : "";
        if (msg.contains("ex_no_overlapping_active_allocation")) {
            return build(HttpStatus.CONFLICT, "SLOT_ALREADY_ALLOCATED", "Selected time interval overlaps an existing booking, hold, or maintenance block", null);
        }
        if (msg.contains("chk_no_self_block")) {
            return build(HttpStatus.BAD_REQUEST, "SELF_BLOCK", "Cannot block yourself", null);
        }
        if (ex instanceof DataIntegrityViolationException) {
            if (msg.contains("uq_active_team_member")) {
                return build(HttpStatus.CONFLICT, "ALREADY_TEAM_MEMBER", "Player is already an active member of this team", null);
            }
            if (msg.contains("uq_detection_external_id")) {
                return build(HttpStatus.CONFLICT, "DUPLICATE_EVENT", "Detection event with this external ID already exists", null);
            }
            log.warn("Constraint violation: {}", msg);
            return build(HttpStatus.CONFLICT, "CONSTRAINT_VIOLATION", "Operation conflicts with existing data", null);
        }
        log.error("Database access error traceId={}", MDC.get("correlationId"), ex);
        return build(HttpStatus.INTERNAL_SERVER_ERROR, "DATABASE_ERROR", "A database error occurred", null);
    }

    @ExceptionHandler(java.io.IOException.class)
    public ResponseEntity<ProblemDetail> handleTransport(java.io.IOException ex,
                                                        jakarta.servlet.http.HttpServletResponse response) {
        // A committed stream cannot be replaced with an RFC 9457 JSON body after disconnect.
        if (response.isCommitted()) {
            log.debug("Connection closed after response started", ex);
            return null;
        }
        return handleUnexpected(ex);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ProblemDetail> handleUnexpected(Exception ex) {
        log.error("Unhandled exception traceId={}", MDC.get("correlationId"), ex);
        return build(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_ERROR", "An unexpected error occurred", null);
    }

    private ResponseEntity<ProblemDetail> build(HttpStatus status, String code, String detail, Map<String, String> fieldErrors) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(status, detail);
        pd.setType(URI.create("https://playgrid.local/errors/" + code.toLowerCase()));
        pd.setTitle(code);
        pd.setProperty("code", code);
        pd.setProperty("timestamp", Instant.now().toString());
        String traceId = MDC.get("correlationId");
        if (traceId != null) {
            pd.setProperty("traceId", traceId);
        }
        if (fieldErrors != null && !fieldErrors.isEmpty()) {
            pd.setProperty("errors", fieldErrors);
        }
        return ResponseEntity.status(status).body(pd);
    }
}

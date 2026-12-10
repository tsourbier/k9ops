package io.k9ops.web.error;

import io.k9ops.application.audit.CorrelationContext;
import io.k9ops.domain.shared.DomainException;
import io.k9ops.domain.shared.ErrorCodes;
import jakarta.validation.ConstraintViolationException;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/** Translates exceptions into stable RFC 9457 problem details without leaking internals. */
@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
public class ApiExceptionHandler {

    private static final Logger LOG = LoggerFactory.getLogger(ApiExceptionHandler.class);

    @ExceptionHandler(DomainException.class)
    public ResponseEntity<ProblemDetail> domain(DomainException exception) {
        HttpStatus status = statusFor(exception.code());
        ProblemDetail problem = problem(status, exception.code(), titleFor(exception.code()), exception.getMessage());
        if (exception.code().equals(ErrorCodes.AUTH_THROTTLED) && exception.retryAfterSeconds() > 0) {
            return ResponseEntity.status(status)
                    .header("Retry-After", Long.toString(exception.retryAfterSeconds()))
                    .body(problem);
        }
        return ResponseEntity.status(status).body(problem);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ProblemDetail> validation(MethodArgumentNotValidException exception) {
        List<Map<String, String>> errors = exception.getBindingResult().getFieldErrors().stream()
                .map(error -> Map.of(
                        "field", error.getField(),
                        "message", error.getDefaultMessage() == null ? "Invalid value" : error.getDefaultMessage()))
                .toList();
        ProblemDetail problem = problem(HttpStatus.UNPROCESSABLE_ENTITY, ErrorCodes.VALIDATION_FAILED,
                "Validation failed", "One or more fields are invalid.");
        problem.setProperty("errors", errors);
        return ResponseEntity.unprocessableEntity().body(problem);
    }

    @ExceptionHandler({ConstraintViolationException.class, HttpMessageNotReadableException.class,
            MissingServletRequestParameterException.class, MethodArgumentTypeMismatchException.class})
    public ResponseEntity<ProblemDetail> malformed(Exception exception) {
        ProblemDetail problem = problem(HttpStatus.UNPROCESSABLE_ENTITY, ErrorCodes.VALIDATION_FAILED,
                "Validation failed", "The request could not be parsed or was missing required values.");
        return ResponseEntity.unprocessableEntity().body(problem);
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ProblemDetail> accessDenied(AccessDeniedException exception) {
        ProblemDetail problem = problem(HttpStatus.FORBIDDEN, ErrorCodes.AUTH_FORBIDDEN, "Forbidden",
                "You are not authorized to perform this action.");
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(problem);
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ProblemDetail> methodNotAllowed(HttpRequestMethodNotSupportedException exception) {
        ProblemDetail problem = problem(HttpStatus.METHOD_NOT_ALLOWED, ErrorCodes.METHOD_NOT_ALLOWED,
                "Method not allowed", "The request method is not supported for this resource.");
        return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED).body(problem);
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ProblemDetail> unsupportedMediaType(HttpMediaTypeNotSupportedException exception) {
        ProblemDetail problem = problem(HttpStatus.UNSUPPORTED_MEDIA_TYPE, ErrorCodes.VALIDATION_FAILED,
                "Unsupported media type", "The request content type is not supported.");
        return ResponseEntity.status(HttpStatus.UNSUPPORTED_MEDIA_TYPE).body(problem);
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ProblemDetail> notFound(NoResourceFoundException exception) {
        ProblemDetail problem = problem(HttpStatus.NOT_FOUND, ErrorCodes.NOT_FOUND, "Not found",
                "The requested resource does not exist.");
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(problem);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ProblemDetail> unexpected(Exception exception) {
        LOG.error("Unhandled request failure (correlationId={})", CorrelationContext.currentOrNew(), exception);
        ProblemDetail problem = problem(HttpStatus.INTERNAL_SERVER_ERROR, ErrorCodes.INTERNAL_ERROR,
                "Internal error", "An unexpected error occurred. Use the correlation ID to contact support.");
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(problem);
    }

    private ProblemDetail problem(HttpStatusCode status, String code, String title, String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setTitle(title);
        problem.setProperty("code", code);
        problem.setProperty("correlationId", CorrelationContext.currentOrNew());
        return problem;
    }

    private HttpStatus statusFor(String code) {
        return switch (code) {
            case ErrorCodes.AUTH_REQUIRED, ErrorCodes.AUTH_INVALID_CREDENTIALS, ErrorCodes.SESSION_INVALID -> HttpStatus.UNAUTHORIZED;
            case ErrorCodes.AUTH_FORBIDDEN -> HttpStatus.FORBIDDEN;
            case ErrorCodes.AUTH_THROTTLED -> HttpStatus.TOO_MANY_REQUESTS;
            case ErrorCodes.NOT_FOUND, ErrorCodes.USER_NOT_FOUND -> HttpStatus.NOT_FOUND;
            case ErrorCodes.USER_EMAIL_CONFLICT, ErrorCodes.USER_LAST_ADMIN, ErrorCodes.USER_VERSION_CONFLICT,
                    ErrorCodes.POLICY_VERSION_CONFLICT, ErrorCodes.INSTALL_ALREADY_COMPLETE,
                    ErrorCodes.SESSION_STATE_CONFLICT -> HttpStatus.CONFLICT;
            case ErrorCodes.VALIDATION_FAILED, ErrorCodes.POLICY_INVALID,
                    ErrorCodes.POLICY_CONFIRMATION_REQUIRED -> HttpStatus.UNPROCESSABLE_ENTITY;
            case ErrorCodes.SECRETS_UNAVAILABLE -> HttpStatus.SERVICE_UNAVAILABLE;
            default -> HttpStatus.BAD_REQUEST;
        };
    }

    private String titleFor(String code) {
        return switch (code) {
            case ErrorCodes.AUTH_INVALID_CREDENTIALS -> "Invalid credentials";
            case ErrorCodes.AUTH_THROTTLED -> "Too many attempts";
            case ErrorCodes.VALIDATION_FAILED, ErrorCodes.POLICY_INVALID -> "Validation failed";
            case ErrorCodes.USER_LAST_ADMIN -> "Last administrator";
            case ErrorCodes.USER_EMAIL_CONFLICT -> "Email already exists";
            case ErrorCodes.USER_VERSION_CONFLICT, ErrorCodes.POLICY_VERSION_CONFLICT -> "Version conflict";
            case ErrorCodes.INSTALL_ALREADY_COMPLETE -> "Installation already complete";
            case ErrorCodes.SESSION_STATE_CONFLICT -> "Session state conflict";
            case ErrorCodes.SECRETS_UNAVAILABLE -> "Secrets provider unavailable";
            default -> "Request failed";
        };
    }
}

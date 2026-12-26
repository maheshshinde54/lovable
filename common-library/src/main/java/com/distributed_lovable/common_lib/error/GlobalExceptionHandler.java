package com.distributed_lovable.common_lib.error;

import com.stripe.exception.StripeException;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.HandlerMapping;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.List;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(BadRequestException.class)
    public ResponseEntity<ApiError> handleBadRequest(BadRequestException ex, HttpServletRequest request) {
        ApiError apiError = new ApiError(HttpStatus.BAD_REQUEST, ex.getMessage());
        log.error(apiError.toString(), ex);
        return jsonError(request, apiError);
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ApiError> handleResourceNotFoundException(ResourceNotFoundException ex, HttpServletRequest request) {
        ApiError apiError = new ApiError(HttpStatus.NOT_FOUND, ex.getResourceName() + " with id " + ex.getResourceId() + " not found.");
        log.error(apiError.toString(), ex);
        return jsonError(request, apiError);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiError> handleInputValidationError(MethodArgumentNotValidException exception, HttpServletRequest request) {
        List<ApiFiledError> errorList = exception.getBindingResult()
                                                 .getFieldErrors()
                                                 .stream()
                                                 .map(exc -> new ApiFiledError(exc.getField(), exc.getDefaultMessage()))
                                                 .toList();
        ApiError apiError = new ApiError(HttpStatus.BAD_REQUEST, "Input validation failed", errorList);
        log.error(apiError.toString(), exception);
        return jsonError(request, apiError);
    }

    // 1. Handle UsernameNotFoundException (Spring Security / Custom)
    @ExceptionHandler(UsernameNotFoundException.class)
    public ResponseEntity<ApiError> handleUserNotFound(UsernameNotFoundException exception, HttpServletRequest request) {
        ApiError apiError = new ApiError(HttpStatus.NOT_FOUND, exception.getMessage(), null);
        log.error("User login failed: {}", exception.getMessage());
        return jsonError(request, apiError);
    }

    // 2. Handle AuthenticationException (Bad Credentials, Locked, etc.)
    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ApiError> handleAuthenticationError(AuthenticationException exception, HttpServletRequest request) {
        ApiError apiError = new ApiError(HttpStatus.UNAUTHORIZED, "Authentication failed: " + exception.getMessage(), null);
        log.error("Security Authentication error: {}", exception.getMessage());
        return jsonError(request, apiError);
    }

    // 3. Handle AccessDeniedException (@PreAuthorize failures)
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ApiError> handleAccessDenied(AccessDeniedException exception, HttpServletRequest request) {
        ApiError apiError = new ApiError(HttpStatus.FORBIDDEN, "You do not have permission to perform this action", null);
        log.error("Access denied: {}", exception.getMessage());
        return jsonError(request, apiError);
    }

    // 4. Handle JWT Related Exceptions (Expired, Malformed)
    @ExceptionHandler(JwtException.class)
    public ResponseEntity<ApiError> handleJwtError(JwtException exception, HttpServletRequest request) {
        ApiError apiError = new ApiError(HttpStatus.UNAUTHORIZED, "Invalid or expired token", null);
        log.error("JWT Error: {}", exception.getMessage());
        return jsonError(request, apiError);
    }

    @ExceptionHandler(StripeException.class)
    public ResponseEntity<ApiError> handleStripeError(StripeException exception, HttpServletRequest request) {
        ApiError apiError = new ApiError(
                HttpStatus.BAD_REQUEST,
                "Payment Provider Error: " + exception.getMessage(),
                null
        );
        log.error("Stripe API error: Status: {}, Code: {}", exception.getStatusCode(), exception.getCode());
        return jsonError(request, apiError);
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ApiError> handleNotFound(NoResourceFoundException exception, HttpServletRequest request) {
        ApiError apiError = new ApiError(HttpStatus.NOT_FOUND, "Endpoint not found: " + exception.getResourcePath(), null);
        log.warn("Resource not found: {}", exception.getResourcePath());
        return jsonError(request, apiError);
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ApiError> handleResponseStatus(ResponseStatusException exception, HttpServletRequest request) {
        HttpStatus status = HttpStatus.resolve(exception.getStatusCode().value());
        if (status == null) {
            status = HttpStatus.INTERNAL_SERVER_ERROR;
        }
        String message = exception.getReason() != null ? exception.getReason() : status.getReasonPhrase();
        ApiError apiError = new ApiError(status, message, null);
        log.warn("Response status error ({}): {}", status, message);
        return jsonError(request, apiError);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiError> handleGeneralException(Exception exception, HttpServletRequest request) {
        ApiError apiError = new ApiError(HttpStatus.INTERNAL_SERVER_ERROR, "An unexpected error occurred", null);
        log.error("Internal Server Error: ", exception);
        return jsonError(request, apiError);
    }

    private ResponseEntity<ApiError> jsonError(HttpServletRequest request, ApiError apiError) {
        // Clears produces=text/event-stream so Spring can serialize JSON errors for SSE endpoints
        request.removeAttribute(HandlerMapping.PRODUCIBLE_MEDIA_TYPES_ATTRIBUTE);
        return ResponseEntity.status(apiError.status())
                             .contentType(MediaType.APPLICATION_JSON)
                             .body(apiError);
    }
}

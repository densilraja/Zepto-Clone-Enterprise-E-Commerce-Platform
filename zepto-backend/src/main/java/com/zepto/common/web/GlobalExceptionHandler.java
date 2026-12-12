package com.zepto.common.web;

import com.zepto.common.exception.BusinessException;
import com.zepto.common.exception.ErrorCode;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestCookieException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/**
 * Translates every exception that escapes a controller into an RFC 9457 {@link ProblemDetail}.
 *
 * <p>Expected failures ({@link BusinessException} and framework validation errors) are logged at
 * {@code WARN} without a stack trace. Anything else is logged at {@code ERROR} with the stack trace
 * and the trace id, while the client only receives a generic message, so internal details never
 * leak.
 */
@Slf4j
@RestControllerAdvice
@RequiredArgsConstructor
public class GlobalExceptionHandler {

  /** Request fields whose rejected values must never be echoed back. */
  private static final Set<String> SENSITIVE_FIELDS =
      Set.of("password", "currentpassword", "newpassword", "signature", "token", "otp");

  private final ProblemDetailFactory problems;

  /**
   * Handles all domain exceptions.
   *
   * @param ex the exception
   * @param request current request
   * @return problem detail with the exception's error code
   */
  @ExceptionHandler(BusinessException.class)
  public ProblemDetail handleBusiness(BusinessException ex, HttpServletRequest request) {
    if (ex.getErrorCode().getStatus().is5xxServerError()) {
      log.error("{} on {}: {}", ex.getErrorCode(), request.getRequestURI(), ex.getMessage(), ex);
    } else {
      log.warn("{} on {}: {}", ex.getErrorCode(), request.getRequestURI(), ex.getMessage());
    }
    return problems.create(ex.getErrorCode(), ex.getMessage(), request.getRequestURI());
  }

  /**
   * Handles {@code @Valid} failures on request bodies.
   *
   * @param ex the exception
   * @param request current request
   * @return 400 problem with a field-level {@code errors} array
   */
  @ExceptionHandler(MethodArgumentNotValidException.class)
  public ProblemDetail handleInvalidBody(
      MethodArgumentNotValidException ex, HttpServletRequest request) {
    List<FieldErrorDetail> errors =
        ex.getBindingResult().getFieldErrors().stream().map(this::toDetail).toList();
    List<FieldErrorDetail> globalErrors =
        ex.getBindingResult().getGlobalErrors().stream()
            .map(e -> new FieldErrorDetail(e.getObjectName(), e.getDefaultMessage(), null))
            .toList();
    return validationProblem(concat(errors, globalErrors), request);
  }

  /**
   * Handles validation failures on {@code @RequestParam} and {@code @PathVariable} arguments.
   *
   * @param ex the exception
   * @param request current request
   * @return 400 problem with a field-level {@code errors} array
   */
  @ExceptionHandler(HandlerMethodValidationException.class)
  public ProblemDetail handleMethodValidation(
      HandlerMethodValidationException ex, HttpServletRequest request) {
    List<FieldErrorDetail> errors =
        ex.getParameterValidationResults().stream()
            .flatMap(
                result ->
                    result.getResolvableErrors().stream()
                        .map(
                            error ->
                                new FieldErrorDetail(
                                    result.getMethodParameter().getParameterName(),
                                    error.getDefaultMessage(),
                                    null)))
            .toList();
    return validationProblem(errors, request);
  }

  /**
   * Handles constraint violations raised by {@code @Validated} services.
   *
   * @param ex the exception
   * @param request current request
   * @return 400 problem with a field-level {@code errors} array
   */
  @ExceptionHandler(ConstraintViolationException.class)
  public ProblemDetail handleConstraintViolation(
      ConstraintViolationException ex, HttpServletRequest request) {
    List<FieldErrorDetail> errors =
        ex.getConstraintViolations().stream()
            .map(v -> new FieldErrorDetail(v.getPropertyPath().toString(), v.getMessage(), null))
            .toList();
    return validationProblem(errors, request);
  }

  /**
   * Handles unreadable JSON bodies.
   *
   * @param ex the exception
   * @param request current request
   * @return 400 problem
   */
  @ExceptionHandler(HttpMessageNotReadableException.class)
  public ProblemDetail handleUnreadable(
      HttpMessageNotReadableException ex, HttpServletRequest request) {
    log.warn("Malformed request body on {}", request.getRequestURI());
    return problems.create(
        ErrorCode.MALFORMED_REQUEST,
        "Request body is missing or is not valid JSON",
        request.getRequestURI());
  }

  /**
   * Handles parameters that cannot be converted to the expected type.
   *
   * @param ex the exception
   * @param request current request
   * @return 400 problem
   */
  @ExceptionHandler(MethodArgumentTypeMismatchException.class)
  public ProblemDetail handleTypeMismatch(
      MethodArgumentTypeMismatchException ex, HttpServletRequest request) {
    Class<?> requiredType = ex.getRequiredType();
    String expected = requiredType == null ? "another type" : requiredType.getSimpleName();
    return problems.create(
        ErrorCode.TYPE_MISMATCH,
        "Parameter '%s' must be of type %s".formatted(ex.getName(), expected),
        request.getRequestURI());
  }

  /**
   * Handles missing request parameters, headers, cookies and multipart parts.
   *
   * @param ex the exception
   * @param request current request
   * @return 400 problem
   */
  @ExceptionHandler({
    MissingServletRequestParameterException.class,
    MissingRequestHeaderException.class,
    MissingRequestCookieException.class,
    MissingServletRequestPartException.class
  })
  public ProblemDetail handleMissing(Exception ex, HttpServletRequest request) {
    return problems.create(ErrorCode.MISSING_PARAMETER, ex.getMessage(), request.getRequestURI());
  }

  /**
   * Handles uploads larger than the multipart limit.
   *
   * @param ex the exception
   * @param request current request
   * @return 400 problem
   */
  @ExceptionHandler(MaxUploadSizeExceededException.class)
  public ProblemDetail handleUploadTooLarge(
      MaxUploadSizeExceededException ex, HttpServletRequest request) {
    return problems.create(
        ErrorCode.INVALID_FILE, "Uploaded file is too large", request.getRequestURI());
  }

  /**
   * Handles authentication failures raised inside controllers or services.
   *
   * @param ex the exception
   * @param request current request
   * @return 401 problem
   */
  @ExceptionHandler(AuthenticationException.class)
  public ProblemDetail handleAuthentication(
      AuthenticationException ex, HttpServletRequest request) {
    return problems.create(
        ErrorCode.UNAUTHORIZED, "Authentication is required", request.getRequestURI());
  }

  /**
   * Handles {@code @PreAuthorize} denials: 401 for anonymous callers, 403 for signed-in ones.
   *
   * @param ex the exception
   * @param request current request
   * @return 401 or 403 problem
   */
  @ExceptionHandler(AccessDeniedException.class)
  public ProblemDetail handleAccessDenied(AccessDeniedException ex, HttpServletRequest request) {
    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
    if (authentication == null || authentication instanceof AnonymousAuthenticationToken) {
      return problems.create(
          ErrorCode.UNAUTHORIZED, "Authentication is required", request.getRequestURI());
    }
    log.warn("Access denied on {}", request.getRequestURI());
    return problems.create(
        ErrorCode.ACCESS_DENIED,
        "You do not have permission to perform this action",
        request.getRequestURI());
  }

  /**
   * Handles unknown paths.
   *
   * @param ex the exception
   * @param request current request
   * @return 404 problem
   */
  @ExceptionHandler(NoResourceFoundException.class)
  public ProblemDetail handleNoResource(NoResourceFoundException ex, HttpServletRequest request) {
    return problems.create(
        ErrorCode.RESOURCE_NOT_FOUND, "No endpoint at this path", request.getRequestURI());
  }

  /**
   * Handles unsupported HTTP methods.
   *
   * @param ex the exception
   * @param request current request
   * @return 405 problem
   */
  @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
  public ProblemDetail handleMethodNotSupported(
      HttpRequestMethodNotSupportedException ex, HttpServletRequest request) {
    return problems.create(ErrorCode.METHOD_NOT_ALLOWED, ex.getMessage(), request.getRequestURI());
  }

  /**
   * Handles optimistic-lock conflicts.
   *
   * @param ex the exception
   * @param request current request
   * @return 409 problem
   */
  @ExceptionHandler(OptimisticLockingFailureException.class)
  public ProblemDetail handleOptimisticLock(
      OptimisticLockingFailureException ex, HttpServletRequest request) {
    log.warn("Optimistic lock conflict on {}", request.getRequestURI());
    return problems.create(
        ErrorCode.CONCURRENT_MODIFICATION,
        "The resource was modified concurrently; reload it and try again",
        request.getRequestURI());
  }

  /**
   * Handles unique and foreign-key violations that slipped past service checks, for example two
   * concurrent registrations with the same email.
   *
   * @param ex the exception
   * @param request current request
   * @return 409 problem
   */
  @ExceptionHandler(DataIntegrityViolationException.class)
  public ProblemDetail handleDataIntegrity(
      DataIntegrityViolationException ex, HttpServletRequest request) {
    log.warn("Data integrity violation on {}: {}", request.getRequestURI(), ex.getMessage());
    return problems.create(
        ErrorCode.RESOURCE_ALREADY_EXISTS,
        "The request conflicts with existing data",
        request.getRequestURI());
  }

  /**
   * Fallback for every unexpected exception.
   *
   * @param ex the exception
   * @param request current request
   * @return 500 problem with a generic message
   */
  @ExceptionHandler(Exception.class)
  public ProblemDetail handleUnexpected(Exception ex, HttpServletRequest request) {
    log.error("Unexpected error on {} {}", request.getMethod(), request.getRequestURI(), ex);
    return problems.create(
        ErrorCode.INTERNAL_ERROR,
        "An unexpected error occurred; quote the traceId when contacting support",
        request.getRequestURI());
  }

  /**
   * Builds a 400 validation problem with the given field errors.
   *
   * @param errors field errors to include
   * @param request current request
   * @return the problem
   */
  private ProblemDetail validationProblem(
      List<FieldErrorDetail> errors, HttpServletRequest request) {
    log.warn("Validation failed on {}: {} error(s)", request.getRequestURI(), errors.size());
    ProblemDetail problem =
        problems.create(
            ErrorCode.VALIDATION_FAILED, "One or more fields are invalid", request.getRequestURI());
    problem.setProperty("errors", errors);
    return problem;
  }

  /**
   * Converts a Spring field error, hiding the rejected value of sensitive fields.
   *
   * @param error the field error
   * @return the client-facing detail
   */
  private FieldErrorDetail toDetail(FieldError error) {
    boolean sensitive = SENSITIVE_FIELDS.contains(error.getField().toLowerCase(Locale.ROOT));
    return new FieldErrorDetail(
        error.getField(), error.getDefaultMessage(), sensitive ? null : error.getRejectedValue());
  }

  /**
   * Concatenates two lists.
   *
   * @param first first list
   * @param second second list
   * @return a new list with all elements of both
   */
  private static List<FieldErrorDetail> concat(
      List<FieldErrorDetail> first, List<FieldErrorDetail> second) {
    return java.util.stream.Stream.concat(first.stream(), second.stream()).toList();
  }
}

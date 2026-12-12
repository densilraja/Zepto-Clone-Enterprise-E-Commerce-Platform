package com.zepto.common.exception;

import org.springframework.http.HttpStatus;

/**
 * Stable, documented error codes returned in the {@code errorCode} field of every problem response.
 * Clients may switch on these values; they never change meaning once released. See {@code
 * docs/ERROR_CODES.md}.
 */
public enum ErrorCode {
  /** Request body or parameters failed Bean Validation. */
  VALIDATION_FAILED(HttpStatus.BAD_REQUEST, "Validation failed"),
  /** Request body is not valid JSON or has the wrong shape. */
  MALFORMED_REQUEST(HttpStatus.BAD_REQUEST, "Malformed request"),
  /** A path or query parameter has the wrong type. */
  TYPE_MISMATCH(HttpStatus.BAD_REQUEST, "Invalid parameter"),
  /** A required request parameter or header is missing. */
  MISSING_PARAMETER(HttpStatus.BAD_REQUEST, "Missing parameter"),
  /** An uploaded file is empty, too large or not an allowed image type. */
  INVALID_FILE(HttpStatus.BAD_REQUEST, "Invalid file"),
  /** No valid access token was sent, or it is expired or tampered with. */
  UNAUTHORIZED(HttpStatus.UNAUTHORIZED, "Authentication required"),
  /** Email or password is wrong. The message never says which. */
  INVALID_CREDENTIALS(HttpStatus.UNAUTHORIZED, "Invalid credentials"),
  /** The refresh token is unknown, expired, revoked or was reused. */
  INVALID_REFRESH_TOKEN(HttpStatus.UNAUTHORIZED, "Invalid refresh token"),
  /** The caller is authenticated but lacks the role for this operation. */
  ACCESS_DENIED(HttpStatus.FORBIDDEN, "Access denied"),
  /** The account is disabled by an administrator. */
  ACCOUNT_DISABLED(HttpStatus.FORBIDDEN, "Account disabled"),
  /** The vendor account has not been approved, or was rejected or suspended. */
  VENDOR_NOT_APPROVED(HttpStatus.FORBIDDEN, "Vendor not approved"),
  /** The resource does not exist or does not belong to the caller. */
  RESOURCE_NOT_FOUND(HttpStatus.NOT_FOUND, "Resource not found"),
  /** The HTTP method is not supported on this path. */
  METHOD_NOT_ALLOWED(HttpStatus.METHOD_NOT_ALLOWED, "Method not allowed"),
  /** A resource with the same unique key already exists. */
  RESOURCE_ALREADY_EXISTS(HttpStatus.CONFLICT, "Resource already exists"),
  /** The resource was changed by someone else; reload and retry. */
  CONCURRENT_MODIFICATION(HttpStatus.CONFLICT, "Concurrent modification"),
  /** The same Idempotency-Key was reused for a different request. */
  IDEMPOTENCY_KEY_REUSED(HttpStatus.CONFLICT, "Idempotency key reused"),
  /** The account is temporarily locked after repeated failed logins. */
  ACCOUNT_LOCKED(HttpStatus.LOCKED, "Account locked"),
  /** A business rule was violated. */
  BUSINESS_RULE_VIOLATION(HttpStatus.UNPROCESSABLE_ENTITY, "Business rule violation"),
  /** The order status change is not allowed from the current status. */
  INVALID_STATE_TRANSITION(HttpStatus.UNPROCESSABLE_ENTITY, "Invalid state transition"),
  /** Not enough available stock for a product. */
  INSUFFICIENT_STOCK(HttpStatus.UNPROCESSABLE_ENTITY, "Insufficient stock"),
  /** The cart has no items. */
  CART_EMPTY(HttpStatus.UNPROCESSABLE_ENTITY, "Cart is empty"),
  /** The product is inactive or deleted and cannot be bought. */
  PRODUCT_UNAVAILABLE(HttpStatus.UNPROCESSABLE_ENTITY, "Product unavailable"),
  /** The coupon is unknown, expired, inactive, used up or below its minimum order amount. */
  COUPON_NOT_APPLICABLE(HttpStatus.UNPROCESSABLE_ENTITY, "Coupon not applicable"),
  /** The payment signature did not match. */
  PAYMENT_VERIFICATION_FAILED(HttpStatus.UNPROCESSABLE_ENTITY, "Payment verification failed"),
  /** The webhook signature did not match. */
  INVALID_WEBHOOK_SIGNATURE(HttpStatus.BAD_REQUEST, "Invalid webhook signature"),
  /** Too many requests from this client; retry later. */
  RATE_LIMITED(HttpStatus.TOO_MANY_REQUESTS, "Too many requests"),
  /** The payment gateway failed or timed out. */
  PAYMENT_GATEWAY_ERROR(HttpStatus.BAD_GATEWAY, "Payment gateway error"),
  /** File storage failed. */
  STORAGE_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "Storage error"),
  /** Unexpected server error. Details are only in the server log, under the trace id. */
  INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "Internal server error");

  private final HttpStatus status;
  private final String title;

  /**
   * Creates an error code.
   *
   * @param status HTTP status returned for this error
   * @param title short, human-readable summary used as the problem title
   */
  ErrorCode(HttpStatus status, String title) {
    this.status = status;
    this.title = title;
  }

  /**
   * Returns the HTTP status for this error.
   *
   * @return the HTTP status
   */
  public HttpStatus getStatus() {
    return status;
  }

  /**
   * Returns the problem title for this error.
   *
   * @return the title
   */
  public String getTitle() {
    return title;
  }
}

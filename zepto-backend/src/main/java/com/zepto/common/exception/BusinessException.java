package com.zepto.common.exception;

import java.util.Objects;

/**
 * Base class of every expected, domain-level failure. The global exception handler turns it into an
 * RFC 9457 problem response using {@link #getErrorCode()}; the message becomes the {@code detail}
 * and must therefore be safe to show to clients.
 */
public class BusinessException extends RuntimeException {

  private static final long serialVersionUID = 1L;

  /** Error code that decides the HTTP status. */
  private final ErrorCode errorCode;

  /**
   * Creates an exception with a client-safe message.
   *
   * @param errorCode error code that decides the HTTP status
   * @param message client-safe detail message
   */
  public BusinessException(ErrorCode errorCode, String message) {
    super(message);
    this.errorCode = Objects.requireNonNull(errorCode, "errorCode");
  }

  /**
   * Creates an exception that wraps a lower-level cause.
   *
   * @param errorCode error code that decides the HTTP status
   * @param message client-safe detail message
   * @param cause underlying exception, logged but never sent to clients
   */
  public BusinessException(ErrorCode errorCode, String message, Throwable cause) {
    super(message, cause);
    this.errorCode = Objects.requireNonNull(errorCode, "errorCode");
  }

  /**
   * Returns the error code of this failure.
   *
   * @return the error code
   */
  public ErrorCode getErrorCode() {
    return errorCode;
  }
}

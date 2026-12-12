package com.zepto.common.exception;

/** Thrown when a client exceeds the request budget of a rate-limited endpoint. */
public class RateLimitExceededException extends BusinessException {

  private static final long serialVersionUID = 1L;

  /**
   * Creates the exception.
   *
   * @param message client-safe detail message
   */
  public RateLimitExceededException(String message) {
    super(ErrorCode.RATE_LIMITED, message);
  }
}

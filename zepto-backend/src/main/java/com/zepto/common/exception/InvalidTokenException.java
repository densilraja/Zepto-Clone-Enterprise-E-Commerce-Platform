package com.zepto.common.exception;

/** Thrown when a refresh token is missing, unknown, expired, revoked or reused. */
public class InvalidTokenException extends BusinessException {

  private static final long serialVersionUID = 1L;

  /**
   * Creates the exception.
   *
   * @param message client-safe detail message
   */
  public InvalidTokenException(String message) {
    super(ErrorCode.INVALID_REFRESH_TOKEN, message);
  }
}

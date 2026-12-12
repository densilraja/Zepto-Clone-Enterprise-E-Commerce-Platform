package com.zepto.common.exception;

/** Thrown when login fails; the message is the same for unknown email and wrong password. */
public class InvalidCredentialsException extends BusinessException {

  private static final long serialVersionUID = 1L;

  /**
   * Creates the exception.
   *
   * @param message client-safe detail message
   */
  public InvalidCredentialsException(String message) {
    super(ErrorCode.INVALID_CREDENTIALS, message);
  }
}

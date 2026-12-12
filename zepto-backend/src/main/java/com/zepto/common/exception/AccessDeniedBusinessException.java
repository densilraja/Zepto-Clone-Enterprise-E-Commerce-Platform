package com.zepto.common.exception;

/**
 * Thrown when an authenticated caller tries an operation their role or account state does not
 * allow.
 */
public class AccessDeniedBusinessException extends BusinessException {

  private static final long serialVersionUID = 1L;

  /**
   * Creates the exception.
   *
   * @param message client-safe detail message
   */
  public AccessDeniedBusinessException(String message) {
    super(ErrorCode.ACCESS_DENIED, message);
  }
}

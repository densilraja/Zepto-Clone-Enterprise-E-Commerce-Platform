package com.zepto.common.exception;

/** Thrown when login is attempted on an account locked after repeated failures. */
public class AccountLockedException extends BusinessException {

  private static final long serialVersionUID = 1L;

  /**
   * Creates the exception.
   *
   * @param message client-safe detail message
   */
  public AccountLockedException(String message) {
    super(ErrorCode.ACCOUNT_LOCKED, message);
  }
}

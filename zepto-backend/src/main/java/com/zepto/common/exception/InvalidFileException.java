package com.zepto.common.exception;

/** Thrown when an uploaded file is empty, too large or not an allowed image. */
public class InvalidFileException extends BusinessException {

  private static final long serialVersionUID = 1L;

  /**
   * Creates the exception.
   *
   * @param message client-safe detail message
   */
  public InvalidFileException(String message) {
    super(ErrorCode.INVALID_FILE, message);
  }

  /**
   * Creates the exception with its cause.
   *
   * @param message client-safe detail message
   * @param cause the underlying failure
   */
  public InvalidFileException(String message, Throwable cause) {
    super(ErrorCode.INVALID_FILE, message, cause);
  }
}

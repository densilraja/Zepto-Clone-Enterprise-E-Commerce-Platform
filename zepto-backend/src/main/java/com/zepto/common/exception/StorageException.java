package com.zepto.common.exception;

/** Thrown when storing or deleting a file in the configured file storage fails. */
public class StorageException extends BusinessException {

  private static final long serialVersionUID = 1L;

  /**
   * Creates the exception.
   *
   * @param message client-safe detail message
   * @param cause underlying I/O or SDK exception
   */
  public StorageException(String message, Throwable cause) {
    super(ErrorCode.STORAGE_ERROR, message, cause);
  }
}

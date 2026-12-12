package com.zepto.common.exception;

/**
 * Thrown when creating a resource whose unique key (email, code, name) is already taken; maps to
 * 409.
 */
public class ResourceAlreadyExistsException extends BusinessException {

  private static final long serialVersionUID = 1L;

  /**
   * Creates the exception.
   *
   * @param message client-safe detail message
   */
  public ResourceAlreadyExistsException(String message) {
    super(ErrorCode.RESOURCE_ALREADY_EXISTS, message);
  }
}

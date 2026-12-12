package com.zepto.common.exception;

/**
 * Thrown when a resource does not exist, or exists but belongs to another user. Returning 404 in
 * the second case avoids revealing that the id exists.
 */
public class ResourceNotFoundException extends BusinessException {

  private static final long serialVersionUID = 1L;

  /**
   * Creates the exception with a free-form message.
   *
   * @param message client-safe detail message
   */
  public ResourceNotFoundException(String message) {
    super(ErrorCode.RESOURCE_NOT_FOUND, message);
  }

  /**
   * Creates the exception for a resource looked up by id.
   *
   * @param resource human-readable resource name, for example {@code Order}
   * @param id the id that was not found
   * @return the exception, ready to throw
   */
  public static ResourceNotFoundException of(String resource, Object id) {
    return new ResourceNotFoundException(resource + " not found with id " + id);
  }
}

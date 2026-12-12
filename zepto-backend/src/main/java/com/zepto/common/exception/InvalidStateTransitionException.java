package com.zepto.common.exception;

/**
 * Thrown when an order or delivery is asked to move to a status that is not reachable from its
 * current status.
 */
public class InvalidStateTransitionException extends BusinessException {

  private static final long serialVersionUID = 1L;

  /**
   * Creates the exception.
   *
   * @param message client-safe detail message
   */
  public InvalidStateTransitionException(String message) {
    super(ErrorCode.INVALID_STATE_TRANSITION, message);
  }
}

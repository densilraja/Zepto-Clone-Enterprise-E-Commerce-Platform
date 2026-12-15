package com.zepto.common.web;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * Standard JSON envelope returned by all successful API endpoints.
 *
 * @param <T> payload type
 * @param success always {@code true} for successful responses
 * @param message human-readable summary of the operation
 * @param data response payload, or {@code null} when the operation produces no body
 */
@JsonInclude(JsonInclude.Include.ALWAYS)
public record ApiResponse<T>(boolean success, String message, T data) {

  /**
   * Builds a successful response with a payload.
   *
   * @param <T> payload type
   * @param message success message
   * @param data response payload
   * @return wrapped response
   */
  public static <T> ApiResponse<T> ok(String message, T data) {
    return new ApiResponse<>(true, message, data);
  }

  /**
   * Builds a successful response without a payload.
   *
   * @param message success message
   * @return wrapped response with {@code null} data
   */
  public static ApiResponse<Void> ok(String message) {
    return new ApiResponse<>(true, message, null);
  }
}

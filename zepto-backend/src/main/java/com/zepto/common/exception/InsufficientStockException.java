package com.zepto.common.exception;

/** Thrown when a product does not have enough available (unreserved) stock for a request. */
public class InsufficientStockException extends BusinessException {

  private static final long serialVersionUID = 1L;

  /**
   * Creates the exception for one product.
   *
   * @param productName name of the product shown to the customer
   * @param requested quantity requested
   * @param available quantity currently available
   */
  public InsufficientStockException(String productName, int requested, int available) {
    super(
        ErrorCode.INSUFFICIENT_STOCK,
        "Only %d unit(s) of %s available, %d requested"
            .formatted(available, productName, requested));
  }
}

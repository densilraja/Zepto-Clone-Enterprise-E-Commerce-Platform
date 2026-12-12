package com.zepto.payment.mapper;

import com.zepto.payment.dto.PaymentResponse;
import com.zepto.payment.entity.Payment;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

/** Maps payments to API responses; the signature is deliberately not mapped. */
@Mapper
public interface PaymentMapper {

  /**
   * Converts a payment.
   *
   * @param payment the payment with its order loaded
   * @param razorpayKeyId public key id for Checkout
   * @return the response
   */
  @Mapping(target = "id", source = "payment.id")
  @Mapping(target = "orderId", source = "payment.order.id")
  @Mapping(target = "orderNumber", source = "payment.order.orderNumber")
  @Mapping(target = "razorpayKeyId", source = "razorpayKeyId")
  PaymentResponse toResponse(Payment payment, String razorpayKeyId);
}

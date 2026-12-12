package com.zepto.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.zepto.common.exception.AccessDeniedBusinessException;
import com.zepto.common.exception.BusinessException;
import com.zepto.common.exception.CouponNotApplicableException;
import com.zepto.common.exception.ErrorCode;
import com.zepto.common.exception.InsufficientStockException;
import com.zepto.common.exception.PaymentException;
import com.zepto.common.exception.RateLimitExceededException;
import com.zepto.common.exception.ResourceNotFoundException;
import com.zepto.common.exception.StorageException;
import com.zepto.common.logging.MaskingUtils;
import com.zepto.common.money.MoneyUtils;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

/** Unit tests for the shared utilities in the {@code common} module. */
class CommonUtilitiesTest {

  @Test
  void moneyIsRoundedHalfEvenAndConvertedToPaise() {
    assertThat(MoneyUtils.normalize(new BigDecimal("10.125"))).isEqualByComparingTo("10.12");
    assertThat(MoneyUtils.normalize(new BigDecimal("10.135"))).isEqualByComparingTo("10.14");
    assertThat(MoneyUtils.toPaise(new BigDecimal("199.99"))).isEqualTo(19_999L);
    assertThat(MoneyUtils.fromPaise(19_999L)).isEqualByComparingTo("199.99");
    assertThat(MoneyUtils.percentOf(new BigDecimal("333"), BigDecimal.TEN))
        .isEqualByComparingTo("33.30");
    assertThatThrownBy(() -> MoneyUtils.toPaise(new BigDecimal("1.001")))
        .isInstanceOf(ArithmeticException.class);
  }

  @Test
  void personalDataIsMasked() {
    assertThat(MaskingUtils.maskEmail("asha@example.com")).isEqualTo("a***@example.com");
    assertThat(MaskingUtils.maskEmail("@example.com")).isEqualTo("***");
    assertThat(MaskingUtils.maskEmail("nope")).isEqualTo("***");
    assertThat(MaskingUtils.maskEmail(null)).isNull();
    assertThat(MaskingUtils.maskPhone("9876543210")).isEqualTo("********10");
    assertThat(MaskingUtils.maskPhone("7")).isEqualTo("7");
    assertThat(MaskingUtils.maskPhone(null)).isNull();
  }

  @Test
  void exceptionsCarryTheirErrorCodes() {
    assertThat(new AccessDeniedBusinessException("x").getErrorCode())
        .isEqualTo(ErrorCode.ACCESS_DENIED);
    assertThat(new CouponNotApplicableException("x").getErrorCode())
        .isEqualTo(ErrorCode.COUPON_NOT_APPLICABLE);
    assertThat(new RateLimitExceededException("x").getErrorCode())
        .isEqualTo(ErrorCode.RATE_LIMITED);
    assertThat(new StorageException("x", null).getErrorCode()).isEqualTo(ErrorCode.STORAGE_ERROR);
    assertThat(new PaymentException("x", new IllegalStateException()).getErrorCode())
        .isEqualTo(ErrorCode.PAYMENT_GATEWAY_ERROR);
    assertThat(new BusinessException(ErrorCode.INTERNAL_ERROR, "x", new IllegalStateException()))
        .hasCauseInstanceOf(IllegalStateException.class);
    assertThat(ResourceNotFoundException.of("Order", 5)).hasMessage("Order not found with id 5");
    assertThat(new InsufficientStockException("Milk", 5, 2))
        .hasMessageContaining("Milk")
        .extracting(e -> ((BusinessException) e).getErrorCode().getStatus())
        .isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
  }
}

package com.zepto.coupon.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.zepto.common.exception.CouponNotApplicableException;
import com.zepto.common.exception.ResourceAlreadyExistsException;
import com.zepto.common.exception.ResourceNotFoundException;
import com.zepto.coupon.dto.AppliedCoupon;
import com.zepto.coupon.dto.CouponRequest;
import com.zepto.coupon.dto.CouponResponse;
import com.zepto.coupon.entity.Coupon;
import com.zepto.coupon.entity.CouponRedemption;
import com.zepto.coupon.entity.DiscountType;
import com.zepto.coupon.mapper.CouponMapperImpl;
import com.zepto.coupon.repository.CouponRedemptionRepository;
import com.zepto.coupon.repository.CouponRepository;
import com.zepto.support.Entities;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

/** Unit tests for {@link CouponServiceImpl} validation and discount rules. */
@ExtendWith(MockitoExtension.class)
class CouponServiceImplTest {

  private static final Instant NOW = Instant.parse("2026-06-01T10:00:00Z");

  @Mock private CouponRepository couponRepository;
  @Mock private CouponRedemptionRepository redemptionRepository;

  private CouponServiceImpl service;

  @BeforeEach
  void setUp() {
    service =
        new CouponServiceImpl(
            couponRepository,
            redemptionRepository,
            new CouponMapperImpl(),
            Clock.fixed(NOW, ZoneOffset.UTC));
  }

  @Test
  void createNormalisesTheCodeAndDefaultsLimits() {
    given(couponRepository.existsByCode("SAVE10")).willReturn(false);
    CouponResponse response = service.create(request(" save10 ", null, null));
    assertThat(response.code()).isEqualTo("SAVE10");
    assertThat(response.perUserLimit()).isEqualTo(1);
    assertThat(response.active()).isTrue();
    verify(couponRepository).save(any(Coupon.class));
  }

  @Test
  void createRejectsDuplicates() {
    given(couponRepository.existsByCode("SAVE10")).willReturn(true);
    assertThatThrownBy(() -> service.create(request("SAVE10", 1, true)))
        .isInstanceOf(ResourceAlreadyExistsException.class);
  }

  @Test
  void updateChangesFieldsAndChecksNewCodeIsFree() {
    Coupon coupon = Entities.withId(coupon(DiscountType.FIXED, "50", null, null), 1);
    given(couponRepository.findById(1L)).willReturn(Optional.of(coupon));
    given(couponRepository.existsByCode("NEWCODE")).willReturn(false);

    CouponResponse response = service.update(1L, request("newcode", 3, false));
    assertThat(response.code()).isEqualTo("NEWCODE");
    assertThat(response.perUserLimit()).isEqualTo(3);
    assertThat(response.active()).isFalse();

    given(couponRepository.existsByCode("TAKEN")).willReturn(true);
    assertThatThrownBy(() -> service.update(1L, request("TAKEN", null, null)))
        .isInstanceOf(ResourceAlreadyExistsException.class);
  }

  @Test
  void updateKeepsActiveFlagWhenNotGivenAndAllowsSameCode() {
    Coupon coupon = Entities.withId(coupon(DiscountType.FIXED, "50", null, null), 1);
    given(couponRepository.findById(1L)).willReturn(Optional.of(coupon));
    assertThat(service.update(1L, request("FLAT", null, null)).active()).isTrue();
    verify(couponRepository, never()).existsByCode("FLAT");
  }

  @Test
  void getListAndDeactivate() {
    Coupon coupon = Entities.withId(coupon(DiscountType.FIXED, "50", null, null), 1);
    given(couponRepository.findById(1L)).willReturn(Optional.of(coupon));
    given(couponRepository.findAll(PageRequest.of(0, 5)))
        .willReturn(new PageImpl<>(List.of(coupon)));

    assertThat(service.get(1L).code()).isEqualTo("FLAT");
    assertThat(service.list(PageRequest.of(0, 5)).content()).hasSize(1);
    service.deactivate(1L);
    assertThat(coupon.isActive()).isFalse();

    given(couponRepository.findById(2L)).willReturn(Optional.empty());
    assertThatThrownBy(() -> service.get(2L)).isInstanceOf(ResourceNotFoundException.class);
  }

  @Test
  void listAvailableHidesExhaustedCoupons() {
    Coupon open = coupon(DiscountType.FIXED, "50", null, null);
    Coupon exhausted = coupon(DiscountType.FIXED, "50", null, 1);
    exhausted.incrementUsage();
    given(couponRepository.findByActiveTrueAndExpiresAtAfterOrderByExpiresAtAsc(NOW))
        .willReturn(List.of(open, exhausted));
    assertThat(service.listAvailable()).hasSize(1);
  }

  @Test
  void evaluateAppliesPercentageWithCap() {
    Coupon coupon = Entities.withId(coupon(DiscountType.PERCENTAGE, "10", "30", null), 7);
    given(couponRepository.findByCode("FLAT")).willReturn(Optional.of(coupon));
    given(redemptionRepository.countByCouponIdAndUserId(7L, 1L)).willReturn(0L);

    AppliedCoupon small = service.evaluate("flat", 1L, new BigDecimal("200.00"));
    assertThat(small.discount()).isEqualByComparingTo("20.00");
    AppliedCoupon capped = service.evaluate("flat", 1L, new BigDecimal("1000.00"));
    assertThat(capped.discount()).isEqualByComparingTo("30.00");
  }

  @Test
  void evaluateRejectsEveryIneligibleCase() {
    given(couponRepository.findByCode("NONE")).willReturn(Optional.empty());
    assertNotApplicable("NONE", "unknown code");

    Coupon inactive = coupon(DiscountType.FIXED, "10", null, null);
    inactive.setActive(false);
    given(couponRepository.findByCode("FLAT")).willReturn(Optional.of(inactive));
    assertNotApplicable("FLAT", "inactive");

    Coupon expired = coupon(DiscountType.FIXED, "10", null, null);
    expired.setExpiresAt(NOW.minusSeconds(1));
    given(couponRepository.findByCode("FLAT")).willReturn(Optional.of(expired));
    assertNotApplicable("FLAT", "expired");

    Coupon exhausted = coupon(DiscountType.FIXED, "10", null, 1);
    exhausted.incrementUsage();
    given(couponRepository.findByCode("FLAT")).willReturn(Optional.of(exhausted));
    assertNotApplicable("FLAT", "fully redeemed");

    Coupon minimum = coupon(DiscountType.FIXED, "10", null, null);
    minimum.setMinimumOrderAmount(new BigDecimal("500"));
    given(couponRepository.findByCode("FLAT")).willReturn(Optional.of(minimum));
    assertNotApplicable("FLAT", "minimum order amount is ₹500.00");

    Coupon used = Entities.withId(coupon(DiscountType.FIXED, "10", null, null), 9);
    given(couponRepository.findByCode("FLAT")).willReturn(Optional.of(used));
    given(redemptionRepository.countByCouponIdAndUserId(9L, 1L)).willReturn(1L);
    assertNotApplicable("FLAT", "maximum number of times");
  }

  @Test
  void redeemCountsUsageAndReleaseUndoesIt() {
    Coupon coupon = Entities.withId(coupon(DiscountType.FIXED, "40", null, null), 3);
    given(couponRepository.lockByCode("FLAT")).willReturn(Optional.of(coupon));
    given(redemptionRepository.countByCouponIdAndUserId(3L, 1L)).willReturn(0L);

    AppliedCoupon applied = service.redeem("FLAT", 1L, 99L, new BigDecimal("300"));
    assertThat(applied.discount()).isEqualByComparingTo("40.00");
    assertThat(coupon.getTimesUsed()).isEqualTo(1);

    CouponRedemption redemption = new CouponRedemption(coupon, 1L, 99L, applied.discount());
    given(redemptionRepository.findByOrderId(99L)).willReturn(Optional.of(redemption));
    service.releaseRedemption(99L);
    assertThat(coupon.getTimesUsed()).isZero();
    verify(redemptionRepository).delete(redemption);

    given(redemptionRepository.findByOrderId(100L)).willReturn(Optional.empty());
    service.releaseRedemption(100L);

    given(couponRepository.lockByCode("GONE")).willReturn(Optional.empty());
    assertThatThrownBy(() -> service.redeem("GONE", 1L, 1L, BigDecimal.TEN))
        .isInstanceOf(CouponNotApplicableException.class);
  }

  @Test
  void fixedDiscountNeverExceedsTheSubtotal() {
    Coupon coupon = coupon(DiscountType.FIXED, "500", null, null);
    coupon.setMinimumOrderAmount(BigDecimal.ZERO);
    assertThat(coupon.discountFor(new BigDecimal("120"))).isEqualByComparingTo("120.00");
    coupon.decrementUsage();
    assertThat(coupon.getTimesUsed()).isZero();
  }

  private void assertNotApplicable(String code, String reason) {
    assertThatThrownBy(() -> service.evaluate(code, 1L, new BigDecimal("200")))
        .isInstanceOf(CouponNotApplicableException.class)
        .hasMessageContaining(reason);
  }

  private static Coupon coupon(DiscountType type, String value, String max, Integer totalLimit) {
    return Coupon.builder()
        .code("FLAT")
        .discountType(type)
        .discountValue(new BigDecimal(value))
        .minimumOrderAmount(new BigDecimal("100"))
        .maximumDiscount(max == null ? null : new BigDecimal(max))
        .expiresAt(NOW.plus(Duration.ofDays(1)))
        .perUserLimit(1)
        .totalUsageLimit(totalLimit)
        .build();
  }

  private static CouponRequest request(String code, Integer perUser, Boolean active) {
    return new CouponRequest(
        code,
        "desc",
        DiscountType.FIXED,
        new BigDecimal("50"),
        new BigDecimal("100"),
        null,
        NOW.plus(Duration.ofDays(5)),
        perUser,
        null,
        active);
  }
}

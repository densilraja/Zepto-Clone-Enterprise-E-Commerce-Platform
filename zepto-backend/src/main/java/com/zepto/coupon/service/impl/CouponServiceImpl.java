package com.zepto.coupon.service.impl;

import com.zepto.common.exception.CouponNotApplicableException;
import com.zepto.common.exception.ResourceAlreadyExistsException;
import com.zepto.common.exception.ResourceNotFoundException;
import com.zepto.common.money.MoneyUtils;
import com.zepto.common.web.PageResponse;
import com.zepto.coupon.dto.AppliedCoupon;
import com.zepto.coupon.dto.CouponRequest;
import com.zepto.coupon.dto.CouponResponse;
import com.zepto.coupon.entity.Coupon;
import com.zepto.coupon.entity.CouponRedemption;
import com.zepto.coupon.mapper.CouponMapper;
import com.zepto.coupon.repository.CouponRedemptionRepository;
import com.zepto.coupon.repository.CouponRepository;
import com.zepto.coupon.service.CouponService;
import java.math.BigDecimal;
import java.time.Clock;
import java.util.List;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Default {@link CouponService}. */
@Slf4j
@Service
@RequiredArgsConstructor
public class CouponServiceImpl implements CouponService {

  static final String NOT_APPLICABLE = "Coupon %s is not applicable: %s";

  private final CouponRepository couponRepository;
  private final CouponRedemptionRepository redemptionRepository;
  private final CouponMapper couponMapper;
  private final Clock clock;

  /** {@inheritDoc} */
  @Override
  @Transactional
  public CouponResponse create(CouponRequest request) {
    String code = normalize(request.code());
    if (couponRepository.existsByCode(code)) {
      throw new ResourceAlreadyExistsException("Coupon code " + code + " already exists");
    }
    Coupon coupon =
        Coupon.builder()
            .code(code)
            .description(request.description())
            .discountType(request.discountType())
            .discountValue(request.discountValue())
            .minimumOrderAmount(request.minimumOrderAmount())
            .maximumDiscount(request.maximumDiscount())
            .expiresAt(request.expiresAt())
            .perUserLimit(request.perUserLimit() == null ? 1 : request.perUserLimit())
            .totalUsageLimit(request.totalUsageLimit())
            .build();
    coupon.setActive(request.active() == null || request.active());
    couponRepository.save(coupon);
    log.info("Created coupon {}", code);
    return couponMapper.toResponse(coupon);
  }

  /** {@inheritDoc} */
  @Override
  @Transactional
  public CouponResponse update(Long couponId, CouponRequest request) {
    Coupon coupon = load(couponId);
    String code = normalize(request.code());
    if (!coupon.getCode().equals(code) && couponRepository.existsByCode(code)) {
      throw new ResourceAlreadyExistsException("Coupon code " + code + " already exists");
    }
    coupon.setCode(code);
    coupon.setDescription(request.description());
    coupon.setDiscountType(request.discountType());
    coupon.setDiscountValue(request.discountValue());
    coupon.setMinimumOrderAmount(request.minimumOrderAmount());
    coupon.setMaximumDiscount(request.maximumDiscount());
    coupon.setExpiresAt(request.expiresAt());
    coupon.setPerUserLimit(request.perUserLimit() == null ? 1 : request.perUserLimit());
    coupon.setTotalUsageLimit(request.totalUsageLimit());
    if (request.active() != null) {
      coupon.setActive(request.active());
    }
    return couponMapper.toResponse(coupon);
  }

  /** {@inheritDoc} */
  @Override
  @Transactional(readOnly = true)
  public CouponResponse get(Long couponId) {
    return couponMapper.toResponse(load(couponId));
  }

  /** {@inheritDoc} */
  @Override
  @Transactional(readOnly = true)
  public PageResponse<CouponResponse> list(Pageable pageable) {
    return PageResponse.from(couponRepository.findAll(pageable), couponMapper::toResponse);
  }

  /** {@inheritDoc} */
  @Override
  @Transactional
  public void deactivate(Long couponId) {
    load(couponId).setActive(false);
    log.info("Deactivated coupon {}", couponId);
  }

  /** {@inheritDoc} */
  @Override
  @Transactional(readOnly = true)
  public List<CouponResponse> listAvailable() {
    return couponRepository
        .findByActiveTrueAndExpiresAtAfterOrderByExpiresAtAsc(clock.instant())
        .stream()
        .filter(c -> !c.isExhausted())
        .map(couponMapper::toResponse)
        .toList();
  }

  /** {@inheritDoc} */
  @Override
  @Transactional(readOnly = true, noRollbackFor = CouponNotApplicableException.class)
  public AppliedCoupon evaluate(String code, Long userId, BigDecimal subtotal) {
    String normalized = normalize(code);
    Coupon coupon =
        couponRepository
            .findByCode(normalized)
            .orElseThrow(() -> notApplicable(normalized, "unknown code"));
    return new AppliedCoupon(coupon.getCode(), checkEligibility(coupon, userId, subtotal));
  }

  /** {@inheritDoc} */
  @Override
  @Transactional(propagation = Propagation.MANDATORY)
  public AppliedCoupon redeem(String code, Long userId, Long orderId, BigDecimal subtotal) {
    String normalized = normalize(code);
    Coupon coupon =
        couponRepository
            .lockByCode(normalized)
            .orElseThrow(() -> notApplicable(normalized, "unknown code"));
    BigDecimal discount = checkEligibility(coupon, userId, subtotal);
    coupon.incrementUsage();
    redemptionRepository.save(new CouponRedemption(coupon, userId, orderId, discount));
    log.info("Coupon {} redeemed on order {}", coupon.getCode(), orderId);
    return new AppliedCoupon(coupon.getCode(), discount);
  }

  /** {@inheritDoc} */
  @Override
  @Transactional(propagation = Propagation.MANDATORY)
  public void releaseRedemption(Long orderId) {
    redemptionRepository
        .findByOrderId(orderId)
        .ifPresent(
            redemption -> {
              redemption.getCoupon().decrementUsage();
              redemptionRepository.delete(redemption);
              log.info("Released coupon redemption of order {}", orderId);
            });
  }

  /**
   * Applies every eligibility rule and returns the discount.
   *
   * @param coupon the coupon
   * @param userId customer
   * @param subtotal subtotal
   * @return the discount
   */
  private BigDecimal checkEligibility(Coupon coupon, Long userId, BigDecimal subtotal) {
    String code = coupon.getCode();
    if (!coupon.isActive()) {
      throw notApplicable(code, "it is inactive");
    }
    if (!coupon.getExpiresAt().isAfter(clock.instant())) {
      throw notApplicable(code, "it has expired");
    }
    if (coupon.isExhausted()) {
      throw notApplicable(code, "it has been fully redeemed");
    }
    if (subtotal.compareTo(coupon.getMinimumOrderAmount()) < 0) {
      throw notApplicable(
          code, "minimum order amount is ₹" + MoneyUtils.normalize(coupon.getMinimumOrderAmount()));
    }
    if (redemptionRepository.countByCouponIdAndUserId(coupon.getId(), userId)
        >= coupon.getPerUserLimit()) {
      throw notApplicable(code, "you have already used it the maximum number of times");
    }
    return coupon.discountFor(subtotal);
  }

  /**
   * Loads a coupon or fails with 404.
   *
   * @param couponId coupon id
   * @return the coupon
   */
  private Coupon load(Long couponId) {
    return couponRepository
        .findById(couponId)
        .orElseThrow(() -> ResourceNotFoundException.of("Coupon", couponId));
  }

  /**
   * Builds the not-applicable exception.
   *
   * @param code coupon code
   * @param reason reason
   * @return the exception
   */
  private static CouponNotApplicableException notApplicable(String code, String reason) {
    return new CouponNotApplicableException(NOT_APPLICABLE.formatted(code, reason));
  }

  /**
   * Normalises a code to upper case.
   *
   * @param code raw code
   * @return trimmed upper-case code
   */
  private static String normalize(String code) {
    return code.trim().toUpperCase(Locale.ROOT);
  }
}

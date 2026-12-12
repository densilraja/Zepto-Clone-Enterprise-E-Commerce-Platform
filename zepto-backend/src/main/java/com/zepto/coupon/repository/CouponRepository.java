package com.zepto.coupon.repository;

import com.zepto.coupon.entity.Coupon;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Persistence for {@link Coupon}. */
public interface CouponRepository extends JpaRepository<Coupon, Long> {

  /**
   * Finds a coupon by code.
   *
   * @param code upper-case code
   * @return the coupon, if any
   */
  Optional<Coupon> findByCode(String code);

  /**
   * Finds and locks a coupon by code, so usage limits are checked and incremented atomically.
   *
   * @param code upper-case code
   * @return the locked coupon, if any
   */
  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select c from Coupon c where c.code = :code")
  Optional<Coupon> lockByCode(@Param("code") String code);

  /**
   * Tells whether a code is taken.
   *
   * @param code upper-case code
   * @return {@code true} if taken
   */
  boolean existsByCode(String code);

  /**
   * Lists coupons a shopper can currently use, soonest expiry first.
   *
   * @param now current time
   * @return active, unexpired coupons
   */
  List<Coupon> findByActiveTrueAndExpiresAtAfterOrderByExpiresAtAsc(Instant now);
}

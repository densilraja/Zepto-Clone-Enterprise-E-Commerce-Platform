package com.zepto.auth.repository;

import com.zepto.auth.entity.PasswordResetOtp;
import java.time.Instant;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Persistence for {@link PasswordResetOtp}. */
public interface PasswordResetOtpRepository extends JpaRepository<PasswordResetOtp, Long> {

  /**
   * Finds the most recent unused OTP for a user.
   *
   * @param userId user id
   * @return latest unused OTP, if any
   */
  Optional<PasswordResetOtp> findTopByUserIdAndUsedAtIsNullOrderByCreatedAtDesc(Long userId);

  /**
   * Marks all unused OTPs for a user as consumed before issuing a fresh one.
   *
   * @param userId user id
   * @param now current time
   * @return number of rows updated
   */
  @Modifying
  @Query(
      "update PasswordResetOtp o set o.usedAt = :now where o.user.id = :userId and o.usedAt is null")
  int invalidateAllForUser(@Param("userId") Long userId, @Param("now") Instant now);
}

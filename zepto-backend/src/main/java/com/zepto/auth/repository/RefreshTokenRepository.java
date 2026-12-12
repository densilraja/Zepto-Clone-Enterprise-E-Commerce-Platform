package com.zepto.auth.repository;

import com.zepto.auth.entity.RefreshToken;
import java.time.Instant;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Persistence for {@link RefreshToken}. */
public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {

  /**
   * Finds a token by the hash of its raw value.
   *
   * @param tokenHash SHA-256 hex
   * @return the token, if any
   */
  Optional<RefreshToken> findByTokenHash(String tokenHash);

  /**
   * Revokes every still-usable token of a family.
   *
   * @param familyId login family
   * @param now revocation time
   * @return number of tokens revoked
   */
  @Modifying
  @Query(
      "update RefreshToken t set t.revokedAt = :now"
          + " where t.familyId = :familyId and t.revokedAt is null")
  int revokeFamily(@Param("familyId") String familyId, @Param("now") Instant now);

  /**
   * Revokes every still-usable token of a user, for example after a password change.
   *
   * @param userId owner
   * @param now revocation time
   * @return number of tokens revoked
   */
  @Modifying
  @Query(
      "update RefreshToken t set t.revokedAt = :now"
          + " where t.user.id = :userId and t.revokedAt is null")
  int revokeAllForUser(@Param("userId") Long userId, @Param("now") Instant now);

  /**
   * Deletes tokens that expired before a cut-off.
   *
   * @param cutoff expiry cut-off
   * @return number of rows deleted
   */
  @Modifying
  @Query("delete from RefreshToken t where t.expiresAt < :cutoff")
  int deleteExpiredBefore(@Param("cutoff") Instant cutoff);
}

package com.zepto.vendor.entity;

import com.zepto.common.entity.BaseEntity;
import com.zepto.common.exception.InvalidStateTransitionException;
import com.zepto.user.entity.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * A seller's shop (table {@code vendors}), owned by exactly one {@link User} with role {@code
 * VENDOR}.
 *
 * <p>Invariants: GSTIN and PAN are unique; {@code status} only changes through {@link
 * #changeStatus}, which enforces {@link VendorStatus#canTransitionTo}; a soft-deleted vendor has
 * {@code deletedAt} set and is hidden from listings.
 */
@Getter
@Setter
@Entity
@Table(name = "vendors")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Vendor extends BaseEntity {

  @Column(name = "shop_name", nullable = false, length = 120)
  private String shopName;

  /** 15-character GST identification number. */
  @Column(name = "gst_number", nullable = false, unique = true, length = 15)
  private String gstNumber;

  /** 10-character permanent account number; optional. */
  @Column(name = "pan_number", unique = true, length = 10)
  private String panNumber;

  @Enumerated(EnumType.STRING)
  @Column(name = "business_type", nullable = false, length = 30)
  private BusinessType businessType;

  @Enumerated(EnumType.STRING)
  @Column(name = "status", nullable = false, length = 20)
  private VendorStatus status;

  /** Why the vendor was rejected or suspended; cleared on approval. */
  @Column(name = "rejection_reason", length = 500)
  private String rejectionReason;

  @OneToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "user_id", nullable = false, unique = true)
  private User user;

  /** Administrator who last approved the vendor. */
  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "approved_by")
  private User approvedBy;

  @Column(name = "approved_at")
  private Instant approvedAt;

  /** Soft-delete marker. */
  @Column(name = "deleted_at")
  private Instant deletedAt;

  /**
   * Creates a pending vendor.
   *
   * @param shopName display name of the shop
   * @param gstNumber GSTIN
   * @param panNumber PAN, may be {@code null}
   * @param businessType kind of business
   * @param user owning account
   */
  @Builder
  public Vendor(
      String shopName, String gstNumber, String panNumber, BusinessType businessType, User user) {
    this.shopName = shopName;
    this.gstNumber = gstNumber;
    this.panNumber = panNumber;
    this.businessType = businessType;
    this.user = user;
    this.status = VendorStatus.PENDING;
  }

  /**
   * Moves the vendor to a new status.
   *
   * @param next target status
   * @param reason reason for rejection or suspension; ignored for approval
   * @param actor administrator making the change
   * @param now current time
   * @throws InvalidStateTransitionException if the transition is not allowed
   */
  public void changeStatus(VendorStatus next, String reason, User actor, Instant now) {
    if (!status.canTransitionTo(next)) {
      throw new InvalidStateTransitionException(
          "Vendor cannot move from " + status + " to " + next);
    }
    status = next;
    if (next == VendorStatus.APPROVED) {
      approvedBy = actor;
      approvedAt = now;
      rejectionReason = null;
    } else {
      rejectionReason = reason;
    }
  }

  /**
   * Tells whether the vendor may sell.
   *
   * @return {@code true} when approved and not deleted
   */
  public boolean isActive() {
    return status == VendorStatus.APPROVED && deletedAt == null;
  }
}

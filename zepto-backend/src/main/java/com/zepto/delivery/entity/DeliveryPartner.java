package com.zepto.delivery.entity;

import com.zepto.common.entity.BaseEntity;
import com.zepto.user.entity.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * A courier (table {@code delivery_partners}) linked to a {@code DELIVERY_PARTNER} account. A
 * partner carries one delivery at a time: {@code available} is cleared on assignment and set again
 * on delivery or cancellation.
 */
@Getter
@Setter
@Entity
@Table(name = "delivery_partners")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class DeliveryPartner extends BaseEntity {

  @OneToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "user_id", nullable = false, unique = true)
  private User user;

  @Column(name = "vehicle_number", nullable = false, length = 20)
  private String vehicleNumber;

  @Column(name = "available", nullable = false)
  private boolean available;

  /**
   * Creates an available partner.
   *
   * @param user the partner's account
   * @param vehicleNumber vehicle registration number
   */
  public DeliveryPartner(User user, String vehicleNumber) {
    this.user = user;
    this.vehicleNumber = vehicleNumber;
    this.available = true;
  }
}

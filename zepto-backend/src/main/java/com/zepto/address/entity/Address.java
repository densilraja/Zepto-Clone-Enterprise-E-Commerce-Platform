package com.zepto.address.entity;

import com.zepto.common.entity.BaseEntity;
import com.zepto.user.entity.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * A saved delivery address of a customer (table {@code addresses}).
 *
 * <p>At most one active address per user is the default. Deleting an address marks it inactive,
 * because orders keep a text snapshot and do not depend on it.
 */
@Getter
@Setter
@Entity
@Table(name = "addresses")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Address extends BaseEntity {

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "user_id", nullable = false)
  private User user;

  @Column(name = "full_name", nullable = false, length = 100)
  private String fullName;

  @Column(name = "phone_number", nullable = false, length = 15)
  private String phoneNumber;

  @Column(name = "house_number", nullable = false, length = 150)
  private String houseNumber;

  @Column(name = "street", nullable = false, length = 255)
  private String street;

  @Column(name = "landmark", length = 255)
  private String landmark;

  @Column(name = "city", nullable = false, length = 100)
  private String city;

  @Column(name = "state", nullable = false, length = 100)
  private String state;

  @Column(name = "pincode", nullable = false, length = 6)
  private String pincode;

  @Enumerated(EnumType.STRING)
  @Column(name = "address_type", nullable = false, length = 20)
  private AddressType addressType;

  @Column(name = "default_address", nullable = false)
  private boolean defaultAddress;

  @Column(name = "active", nullable = false)
  private boolean active;

  @Column(name = "latitude", precision = 10, scale = 7)
  private BigDecimal latitude;

  @Column(name = "longitude", precision = 10, scale = 7)
  private BigDecimal longitude;

  /**
   * Creates an active address.
   *
   * @param user owner
   * @param fullName recipient name
   * @param phoneNumber recipient phone
   * @param houseNumber flat or house number
   * @param street street
   * @param landmark optional landmark
   * @param city city
   * @param state state
   * @param pincode PIN code
   * @param addressType label
   * @param latitude optional GPS latitude
   * @param longitude optional GPS longitude
   */
  @Builder
  @SuppressWarnings("checkstyle:ParameterNumber")
  public Address(
      User user,
      String fullName,
      String phoneNumber,
      String houseNumber,
      String street,
      String landmark,
      String city,
      String state,
      String pincode,
      AddressType addressType,
      BigDecimal latitude,
      BigDecimal longitude) {
    this.user = user;
    this.fullName = fullName;
    this.phoneNumber = phoneNumber;
    this.houseNumber = houseNumber;
    this.street = street;
    this.landmark = landmark;
    this.city = city;
    this.state = state;
    this.pincode = pincode;
    this.addressType = addressType;
    this.latitude = latitude;
    this.longitude = longitude;
    this.active = true;
  }

  /**
   * Formats the address on one line, as stored on orders.
   *
   * @return the formatted address
   */
  public String toSingleLine() {
    StringBuilder sb = new StringBuilder().append(houseNumber).append(", ").append(street);
    if (landmark != null && !landmark.isBlank()) {
      sb.append(", near ").append(landmark);
    }
    return sb.append(", ")
        .append(city)
        .append(", ")
        .append(state)
        .append(" - ")
        .append(pincode)
        .toString();
  }
}

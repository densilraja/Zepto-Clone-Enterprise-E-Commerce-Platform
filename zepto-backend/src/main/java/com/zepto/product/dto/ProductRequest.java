package com.zepto.product.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

/**
 * Create or update a product.
 *
 * @param name display name
 * @param description optional description
 * @param price list price in rupees, greater than zero
 * @param discountPrice optional sale price, lower than {@code price}
 * @param brand optional brand
 * @param unit optional pack size, for example {@code 1 kg}
 * @param categoryId category id
 * @param active whether shoppers can see it; defaults to {@code true}
 */
public record ProductRequest(
    @Schema(example = "Alphonso Mango") @NotBlank @Size(max = 150) String name,
    @Size(max = 1000) String description,
    @Schema(example = "499.00")
        @NotNull
        @DecimalMin(value = "0.01")
        @Digits(integer = 8, fraction = 2)
        BigDecimal price,
    @Schema(example = "449.00") @DecimalMin(value = "0.01") @Digits(integer = 8, fraction = 2)
        BigDecimal discountPrice,
    @Size(max = 100) String brand,
    @Schema(example = "1 kg") @Size(max = 50) String unit,
    @NotNull @Positive Long categoryId,
    Boolean active) {

  /**
   * Cross-field rule: the discount price must be lower than the list price.
   *
   * @return {@code true} when valid
   */
  @JsonIgnore
  @AssertTrue(message = "discountPrice must be lower than price")
  public boolean isDiscountValid() {
    return discountPrice == null || price == null || discountPrice.compareTo(price) < 0;
  }
}

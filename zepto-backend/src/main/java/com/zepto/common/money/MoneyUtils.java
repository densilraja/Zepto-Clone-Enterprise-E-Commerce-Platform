package com.zepto.common.money;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Money arithmetic in Indian rupees.
 *
 * <p>All amounts are {@link BigDecimal} with two decimal places, rounded with {@link
 * RoundingMode#HALF_EVEN} (banker's rounding) so that rounding errors do not accumulate in one
 * direction. Never use {@code double} or {@code intValue()} for money.
 */
public final class MoneyUtils {

  /** Number of decimal places for rupee amounts. */
  public static final int SCALE = 2;

  /** Rounding mode for every money calculation. */
  public static final RoundingMode ROUNDING = RoundingMode.HALF_EVEN;

  /** ISO 4217 currency code used for every amount. */
  public static final String CURRENCY = "INR";

  /** Zero rupees at the money scale. */
  public static final BigDecimal ZERO = BigDecimal.ZERO.setScale(SCALE, ROUNDING);

  private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

  /** Prevents instantiation. */
  private MoneyUtils() {}

  /**
   * Rounds an amount to the money scale.
   *
   * @param amount the amount, not {@code null}
   * @return the amount with two decimal places
   */
  public static BigDecimal normalize(BigDecimal amount) {
    return amount.setScale(SCALE, ROUNDING);
  }

  /**
   * Converts rupees to paise exactly, as required by the payment gateway.
   *
   * @param rupees amount in rupees with at most two decimal places
   * @return amount in paise
   * @throws ArithmeticException if the amount has more than two decimals or overflows a long
   */
  public static long toPaise(BigDecimal rupees) {
    return rupees.movePointRight(SCALE).longValueExact();
  }

  /**
   * Converts paise back to rupees.
   *
   * @param paise amount in paise
   * @return amount in rupees with two decimal places
   */
  public static BigDecimal fromPaise(long paise) {
    return BigDecimal.valueOf(paise, SCALE);
  }

  /**
   * Returns {@code percent}% of {@code amount}, rounded to the paisa.
   *
   * @param amount base amount
   * @param percent percentage, for example {@code 12.5}
   * @return the percentage of the amount
   */
  public static BigDecimal percentOf(BigDecimal amount, BigDecimal percent) {
    return amount.multiply(percent).divide(HUNDRED, SCALE, ROUNDING);
  }
}

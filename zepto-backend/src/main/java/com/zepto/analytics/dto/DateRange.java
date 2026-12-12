package com.zepto.analytics.dto;

import com.zepto.common.exception.BusinessException;
import com.zepto.common.exception.ErrorCode;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;

/**
 * An inclusive range of UTC days.
 *
 * @param from first day
 * @param to last day
 */
public record DateRange(LocalDate from, LocalDate to) {

  /** Default length of a range when the caller gives no start. */
  public static final int DEFAULT_DAYS = 30;

  /** Longest allowed range. */
  public static final int MAX_DAYS = 366;

  /**
   * Validates the range.
   *
   * @param from first day
   * @param to last day
   * @throws BusinessException if the range is reversed or too long
   */
  public DateRange {
    if (from.isAfter(to)) {
      throw new BusinessException(ErrorCode.VALIDATION_FAILED, "'from' must not be after 'to'");
    }
    if (ChronoUnit.DAYS.between(from, to) >= MAX_DAYS) {
      throw new BusinessException(
          ErrorCode.VALIDATION_FAILED, "Range must be at most " + MAX_DAYS + " days");
    }
  }

  /**
   * Builds a range from optional bounds: {@code to} defaults to today and {@code from} to {@link
   * #DEFAULT_DAYS} days before {@code to}.
   *
   * @param from optional first day
   * @param to optional last day
   * @param clock clock for "today"
   * @return the range
   */
  public static DateRange of(LocalDate from, LocalDate to, Clock clock) {
    LocalDate end = to == null ? LocalDate.now(clock.withZone(ZoneOffset.UTC)) : to;
    LocalDate start = from == null ? end.minusDays(DEFAULT_DAYS - 1L) : from;
    return new DateRange(start, end);
  }

  /**
   * Returns the first instant of the range.
   *
   * @return start, inclusive
   */
  public Instant startInclusive() {
    return from.atStartOfDay(ZoneOffset.UTC).toInstant();
  }

  /**
   * Returns the first instant after the range.
   *
   * @return end, exclusive
   */
  public Instant endExclusive() {
    return to.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant();
  }
}

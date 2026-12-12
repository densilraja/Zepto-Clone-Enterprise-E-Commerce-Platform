package com.zepto.order.service;

import com.github.f4b6a3.ulid.UlidCreator;
import java.time.Clock;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import org.springframework.stereotype.Component;

/**
 * Generates order numbers of the form {@code ZPT-yyyyMMdd-<ULID>}.
 *
 * <p>The date prefix helps support staff; the ULID (48-bit time plus 80 random bits, monotonic
 * within a millisecond) makes numbers collision-free and non-guessable, unlike a timestamp. See ADR
 * 0007. Thread-safe.
 */
@Component
public class OrderNumberGenerator {

  private static final DateTimeFormatter DATE =
      DateTimeFormatter.ofPattern("yyyyMMdd").withZone(ZoneOffset.UTC);

  private final Clock clock;

  /**
   * Creates the generator.
   *
   * @param clock clock for the date prefix
   */
  public OrderNumberGenerator(Clock clock) {
    this.clock = clock;
  }

  /**
   * Returns a new order number.
   *
   * @return the order number, 39 characters long
   */
  public String next() {
    return "ZPT-" + DATE.format(clock.instant()) + "-" + UlidCreator.getMonotonicUlid();
  }
}

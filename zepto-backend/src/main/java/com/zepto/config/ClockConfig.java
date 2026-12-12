package com.zepto.config;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Provides the UTC {@link Clock} injected wherever the current time is needed. */
@Configuration
public class ClockConfig {

  /**
   * System clock in UTC. Tests replace it with a fixed clock.
   *
   * @return the clock
   */
  @Bean
  public Clock clock() {
    return Clock.systemUTC();
  }
}

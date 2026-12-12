package com.zepto.common.web;

import com.zepto.common.exception.ErrorCode;
import com.zepto.common.logging.MdcKeys;
import java.net.URI;
import java.time.Clock;
import java.time.Instant;
import java.util.Locale;
import org.slf4j.MDC;
import org.springframework.http.ProblemDetail;
import org.springframework.stereotype.Component;

/**
 * Builds RFC 9457 problem details with the fields every Zepto error response carries: {@code type},
 * {@code title}, {@code status}, {@code detail}, {@code instance}, {@code errorCode}, {@code
 * timestamp} and {@code traceId}.
 *
 * <p>Shared by the global exception handler and the security entry point so that 401 and 403
 * responses produced outside Spring MVC look exactly like all other errors.
 */
@Component
public class ProblemDetailFactory {

  /** Base URI of the error type documentation. */
  public static final String TYPE_BASE = "https://zepto.example.com/problems/";

  private final Clock clock;

  /**
   * Creates the factory.
   *
   * @param clock clock used for the {@code timestamp} property
   */
  public ProblemDetailFactory(Clock clock) {
    this.clock = clock;
  }

  /**
   * Creates a problem detail for an error code.
   *
   * @param code the error code, which decides status, title and type
   * @param detail client-safe explanation of this occurrence
   * @param path request path, used as {@code instance}
   * @return the populated problem detail
   */
  public ProblemDetail create(ErrorCode code, String detail, String path) {
    ProblemDetail problem = ProblemDetail.forStatusAndDetail(code.getStatus(), detail);
    problem.setType(URI.create(TYPE_BASE + code.name().toLowerCase(Locale.ROOT).replace('_', '-')));
    problem.setTitle(code.getTitle());
    if (path != null) {
      problem.setInstance(URI.create(path));
    }
    problem.setProperty("errorCode", code.name());
    problem.setProperty("timestamp", Instant.now(clock));
    problem.setProperty("traceId", MDC.get(MdcKeys.TRACE_ID));
    return problem;
  }
}

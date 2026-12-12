package com.zepto.common.logging;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.UUID;
import java.util.regex.Pattern;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Gives every request a correlation id.
 *
 * <p>The id is taken from the incoming {@value #HEADER} header when it is a safe token (letters,
 * digits, dashes, at most 64 characters), otherwise a random UUID is generated. It is put into the
 * MDC as {@link MdcKeys#TRACE_ID}, echoed in the response header and copied into every problem
 * response, so a client error can be matched with the server log.
 *
 * <p>Runs before Spring Security so that authentication failures are correlated too.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class CorrelationIdFilter extends OncePerRequestFilter {

  /** Header used to read and return the correlation id. */
  public static final String HEADER = "X-Request-Id";

  private static final Pattern SAFE_ID = Pattern.compile("^[A-Za-z0-9-]{1,64}$");

  /**
   * Sets the correlation id for the duration of the request and clears the MDC afterwards.
   *
   * @param request current request
   * @param response current response
   * @param chain remaining filter chain
   * @throws ServletException if a later filter fails
   * @throws IOException if writing the response fails
   */
  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain chain)
      throws ServletException, IOException {
    String traceId = resolveTraceId(request.getHeader(HEADER));
    MDC.put(MdcKeys.TRACE_ID, traceId);
    response.setHeader(HEADER, traceId);
    try {
      chain.doFilter(request, response);
    } finally {
      MDC.remove(MdcKeys.TRACE_ID);
      MDC.remove(MdcKeys.USER_ID);
    }
  }

  /**
   * Returns the incoming id if it is safe to log, otherwise a new random id.
   *
   * @param incoming value of the request header, may be {@code null}
   * @return the correlation id to use
   */
  static String resolveTraceId(String incoming) {
    if (incoming != null && SAFE_ID.matcher(incoming).matches()) {
      return incoming;
    }
    return UUID.randomUUID().toString();
  }
}

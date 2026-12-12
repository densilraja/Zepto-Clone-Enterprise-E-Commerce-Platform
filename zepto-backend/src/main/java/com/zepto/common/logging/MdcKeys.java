package com.zepto.common.logging;

/** Names of the MDC entries added to every log line of a request. */
public final class MdcKeys {

  /** Correlation id of the request, also returned as {@code X-Request-Id}. */
  public static final String TRACE_ID = "traceId";

  /** Id of the authenticated user, or absent for anonymous requests. */
  public static final String USER_ID = "userId";

  /** Prevents instantiation. */
  private MdcKeys() {}
}

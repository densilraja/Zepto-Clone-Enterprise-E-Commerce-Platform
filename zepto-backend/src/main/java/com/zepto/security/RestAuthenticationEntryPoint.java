package com.zepto.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.zepto.common.exception.ErrorCode;
import com.zepto.common.web.ProblemDetailFactory;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;

/**
 * Answers unauthenticated requests to protected endpoints with a 401 problem response, including
 * the reason recorded by {@link JwtAuthenticationFilter} when a token was rejected.
 */
@Component
@RequiredArgsConstructor
public class RestAuthenticationEntryPoint implements AuthenticationEntryPoint {

  private final ProblemDetailFactory problems;
  private final ObjectMapper objectMapper;

  /**
   * Writes the 401 response.
   *
   * @param request current request
   * @param response current response
   * @param authException reason authentication is required
   * @throws IOException if writing fails
   */
  @Override
  public void commence(
      HttpServletRequest request,
      HttpServletResponse response,
      AuthenticationException authException)
      throws IOException {
    Object reason = request.getAttribute(JwtAuthenticationFilter.AUTH_ERROR_ATTRIBUTE);
    String detail = reason == null ? "Authentication is required" : reason.toString();
    ProblemDetail problem =
        problems.create(ErrorCode.UNAUTHORIZED, detail, request.getRequestURI());
    response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
    response.setHeader("WWW-Authenticate", "Bearer");
    response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
    objectMapper.writeValue(response.getOutputStream(), problem);
  }
}

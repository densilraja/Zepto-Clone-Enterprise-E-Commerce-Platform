package com.zepto.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.zepto.common.exception.ErrorCode;
import com.zepto.common.web.ProblemDetailFactory;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;

/** Answers requests rejected by URL-based authorisation with a 403 problem response. */
@Component
@RequiredArgsConstructor
public class RestAccessDeniedHandler implements AccessDeniedHandler {

  private final ProblemDetailFactory problems;
  private final ObjectMapper objectMapper;

  /**
   * Writes the 403 response.
   *
   * @param request current request
   * @param response current response
   * @param accessDeniedException the denial
   * @throws IOException if writing fails
   */
  @Override
  public void handle(
      HttpServletRequest request,
      HttpServletResponse response,
      AccessDeniedException accessDeniedException)
      throws IOException {
    response.setStatus(HttpServletResponse.SC_FORBIDDEN);
    response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
    objectMapper.writeValue(
        response.getOutputStream(),
        problems.create(
            ErrorCode.ACCESS_DENIED,
            "You do not have permission to perform this action",
            request.getRequestURI()));
  }
}

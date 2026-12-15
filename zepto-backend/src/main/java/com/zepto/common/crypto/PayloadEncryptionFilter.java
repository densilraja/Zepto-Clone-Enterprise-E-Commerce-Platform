package com.zepto.common.crypto;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.zepto.common.exception.ErrorCode;
import com.zepto.common.web.ProblemDetailFactory;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.ContentCachingResponseWrapper;

/**
 * Transparently decrypts incoming JSON request bodies and encrypts outgoing JSON response bodies
 * for {@code /api/v1/**} using AES-256-GCM.
 *
 * <p>External Razorpay webhooks ({@code /api/v1/payments/webhook}) and non-API paths ({@code
 * /actuator/**}, {@code /swagger-ui/**}, {@code /uploads/**}) are excluded.
 */
@Slf4j
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 20)
@ConditionalOnProperty(prefix = "app.encryption", name = "enabled", havingValue = "true")
@RequiredArgsConstructor
public class PayloadEncryptionFilter extends OncePerRequestFilter {

  /** Header set on encrypted responses so clients can reliably detect encrypted payloads. */
  public static final String ENCRYPTED_HEADER = "X-Payload-Encrypted";

  /** Header advertising the AES key version used for zero-downtime key rotation. */
  public static final String KEY_ID_HEADER = "X-Key-Id";

  private static final String API_PREFIX = "/api/v1/";
  private static final String WEBHOOK_PATH = "/api/v1/payments/webhook";

  private final AesGcmCryptoService cryptoService;
  private final ObjectMapper objectMapper;
  private final ProblemDetailFactory problemDetailFactory;

  /** {@inheritDoc} */
  @Override
  protected boolean shouldNotFilter(HttpServletRequest request) {
    String path = request.getRequestURI();
    return path == null || !path.startsWith(API_PREFIX) || WEBHOOK_PATH.equals(path);
  }

  /** {@inheritDoc} */
  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
      throws ServletException, IOException {
    HttpServletRequest requestToUse = decryptRequestIfNeeded(request, response);
    if (requestToUse == null) {
      return;
    }

    ContentCachingResponseWrapper wrappedResponse = new ContentCachingResponseWrapper(response);
    filterChain.doFilter(requestToUse, wrappedResponse);

    byte[] responseBytes = wrappedResponse.getContentAsByteArray();
    if (responseBytes.length == 0 || !isJsonContentType(wrappedResponse.getContentType())) {
      wrappedResponse.copyBodyToResponse();
      return;
    }

    String encrypted = cryptoService.encrypt(new String(responseBytes, StandardCharsets.UTF_8));
    byte[] envelopeBytes = objectMapper.writeValueAsBytes(new EncryptedPayload(encrypted));
    response.setHeader(ENCRYPTED_HEADER, "true");
    response.setHeader(KEY_ID_HEADER, cryptoService.activeKeyId());
    response.setContentLength(envelopeBytes.length);
    response.getOutputStream().write(envelopeBytes);
  }

  /**
   * Decrypts a JSON request body if present, or writes a 400 error and returns {@code null}.
   *
   * @param request incoming HTTP request
   * @param response outgoing HTTP response
   * @return the original or wrapped request, or {@code null} if an error was written
   * @throws IOException if reading or writing fails
   */
  private HttpServletRequest decryptRequestIfNeeded(
      HttpServletRequest request, HttpServletResponse response) throws IOException {
    if (!isJsonRequest(request)) {
      return request;
    }
    byte[] rawBytes = request.getInputStream().readAllBytes();
    if (rawBytes.length == 0) {
      return request;
    }
    try {
      EncryptedPayload envelope = objectMapper.readValue(rawBytes, EncryptedPayload.class);
      if (envelope == null || envelope.payload() == null || envelope.payload().isBlank()) {
        writeEncryptedError(
            request,
            response,
            "Request body must be an encrypted payload envelope {\"payload\": \"...\"}");
        return null;
      }
      String plaintext =
          cryptoService.decrypt(envelope.payload(), request.getHeader(KEY_ID_HEADER));
      return new DecryptedRequestWrapper(request, plaintext.getBytes(StandardCharsets.UTF_8));
    } catch (PayloadEncryptionException ex) {
      log.warn(
          "Rejected invalid encrypted request on {}: {}", request.getRequestURI(), ex.getMessage());
      writeEncryptedError(request, response, ex.getMessage());
      return null;
    } catch (IOException ex) {
      log.warn("Rejected malformed encrypted envelope on {}", request.getRequestURI());
      writeEncryptedError(
          request, response, "Request body must be valid JSON containing an encrypted payload");
      return null;
    }
  }

  /**
   * Checks whether an incoming request carries a JSON content type.
   *
   * @param request current HTTP request
   * @return {@code true} if the request content type is JSON
   */
  private static boolean isJsonRequest(HttpServletRequest request) {
    return isJsonContentType(request.getContentType());
  }

  /**
   * Checks whether a {@code Content-Type} header denotes a JSON media type (including {@code
   * application/problem+json}).
   *
   * @param contentType raw header value
   * @return {@code true} if JSON
   */
  private static boolean isJsonContentType(String contentType) {
    if (contentType == null) {
      return false;
    }
    String lower = contentType.toLowerCase(Locale.ROOT);
    return lower.contains("application/json") || lower.contains("+json");
  }

  /**
   * Writes an encrypted 400 RFC 9457 {@link ProblemDetail} response when request decryption fails.
   *
   * @param request current HTTP request
   * @param response current HTTP response
   * @param detail client-safe error message
   * @throws IOException if writing fails
   */
  private void writeEncryptedError(
      HttpServletRequest request, HttpServletResponse response, String detail) throws IOException {
    ProblemDetail problem =
        problemDetailFactory.create(ErrorCode.MALFORMED_REQUEST, detail, request.getRequestURI());
    String problemJson = objectMapper.writeValueAsString(problem);
    byte[] envelopeBytes =
        objectMapper.writeValueAsBytes(new EncryptedPayload(cryptoService.encrypt(problemJson)));
    response.setStatus(ErrorCode.MALFORMED_REQUEST.getStatus().value());
    response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
    response.setCharacterEncoding(StandardCharsets.UTF_8.name());
    response.setHeader(ENCRYPTED_HEADER, "true");
    response.setHeader(KEY_ID_HEADER, cryptoService.activeKeyId());
    response.setContentLength(envelopeBytes.length);
    response.getOutputStream().write(envelopeBytes);
  }
}

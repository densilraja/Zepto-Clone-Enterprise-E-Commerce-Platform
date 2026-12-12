package com.zepto.security;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * CORS settings ({@code app.cors.*}), driven by {@code CORS_ALLOWED_ORIGINS} (comma-separated).
 *
 * @param allowedOrigins exact origins allowed to call the API with credentials
 */
@ConfigurationProperties(prefix = "app.cors")
public record CorsProperties(List<String> allowedOrigins) {

  /**
   * Creates the properties with an immutable copy of the origins.
   *
   * @param allowedOrigins exact origins allowed to call the API with credentials
   */
  public CorsProperties {
    allowedOrigins = allowedOrigins == null ? List.of() : List.copyOf(allowedOrigins);
  }
}

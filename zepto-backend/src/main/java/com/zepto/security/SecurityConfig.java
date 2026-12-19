package com.zepto.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.zepto.common.web.ProblemDetailFactory;
import java.time.Duration;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.annotation.web.configurers.HeadersConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

/**
 * HTTP security: stateless JWT authentication, CORS, security headers, rate limiting and the coarse
 * URL rules. Fine-grained rules are {@code @PreAuthorize} annotations on controllers (see {@link
 * Roles}); ownership checks are done in services.
 *
 * <p>CSRF protection is disabled because the API authenticates with a bearer header, which a
 * browser never adds on its own; the only cookie (the refresh token) is {@code SameSite=Strict} and
 * scoped to the auth path (ADR 0005).
 */
@Slf4j
@Configuration
@EnableMethodSecurity
@RequiredArgsConstructor
public class SecurityConfig {

  /** Paths reachable without a token, for any method. */
  private static final String[] PUBLIC_PATHS = {
    "/api/v1/auth/login",
    "/api/v1/auth/register",
    "/api/v1/auth/refresh",
    "/api/v1/auth/logout",
    "/api/v1/auth/forgot-password",
    "/api/v1/auth/reset-password",
    "/api/v1/vendors/register",
    "/api/v1/payments/webhook",
    "/actuator/health/**",
    "/actuator/info",
    "/actuator/prometheus",
    "/error"
  };

  /** Read-only catalogue paths open to anonymous shoppers. */
  private static final String[] PUBLIC_GET_PATHS = {
    "/api/v1/products/**", "/api/v1/categories/**", "/uploads/**"
  };

  /** Swagger UI and OpenAPI document paths. */
  private static final String[] API_DOC_PATHS = {
    "/swagger-ui/**", "/swagger-ui.html", "/v3/api-docs/**"
  };

  private static final String CONTENT_SECURITY_POLICY =
      "default-src 'self'; img-src 'self' data:; style-src 'self' 'unsafe-inline'; "
          + "script-src 'self'; frame-ancestors 'none'; object-src 'none'";

  private final JwtService jwtService;
  private final RestAuthenticationEntryPoint authenticationEntryPoint;
  private final RestAccessDeniedHandler accessDeniedHandler;
  private final CorsProperties corsProperties;
  private final SecurityHeadersProperties headersProperties;
  private final RateLimitProperties rateLimitProperties;
  private final ProblemDetailFactory problemDetailFactory;
  private final ObjectMapper objectMapper;
  private final ObjectProvider<StringRedisTemplate> redisTemplateProvider;

  /**
   * Builds the security filter chain.
   *
   * @param http the HTTP security builder
   * @return the filter chain
   * @throws Exception if the configuration is invalid
   */
  @Bean
  public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
    http.csrf(AbstractHttpConfigurer::disable)
        .cors(cors -> cors.configurationSource(corsConfigurationSource()))
        .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .httpBasic(AbstractHttpConfigurer::disable)
        .formLogin(AbstractHttpConfigurer::disable)
        .logout(AbstractHttpConfigurer::disable)
        .headers(this::configureHeaders)
        .exceptionHandling(
            e ->
                e.authenticationEntryPoint(authenticationEntryPoint)
                    .accessDeniedHandler(accessDeniedHandler))
        .authorizeHttpRequests(
            auth -> {
              if (!headersProperties.isSecurityEnabled()) {
                log.warn(
                    "SECURITY IS DISABLED (app.security.enabled=false) — for local/Bruno testing"
                        + " only! Never disable in production.");
                auth.anyRequest().permitAll();
                return;
              }
              auth.requestMatchers(HttpMethod.OPTIONS, "/**").permitAll();
              auth.requestMatchers(PUBLIC_PATHS).permitAll();
              auth.requestMatchers(HttpMethod.GET, PUBLIC_GET_PATHS).permitAll();
              if (headersProperties.apiDocsPublic()) {
                auth.requestMatchers(API_DOC_PATHS).permitAll();
              } else {
                auth.requestMatchers(API_DOC_PATHS).hasRole("ADMIN");
              }
              auth.requestMatchers("/actuator/**").hasRole("ADMIN");
              auth.requestMatchers("/api/v1/admin/**").hasRole("ADMIN");
              auth.anyRequest().authenticated();
            })
        .addFilterBefore(
            new JwtAuthenticationFilter(jwtService), UsernamePasswordAuthenticationFilter.class);
    if (!headersProperties.isSecurityEnabled()) {
      http.addFilterAfter(
          new DevBypassAuthenticationFilter(headersProperties), JwtAuthenticationFilter.class);
    } else {
      http.addFilterBefore(
          new RateLimitFilter(
              rateLimitProperties, problemDetailFactory, objectMapper, buildRateLimitStore()),
          JwtAuthenticationFilter.class);
    }
    return http.build();
  }

  /**
   * Password hashing with BCrypt (strength 12).
   *
   * @return the password encoder
   */
  @Bean
  public PasswordEncoder passwordEncoder() {
    return new BCryptPasswordEncoder(12);
  }

  /**
   * CORS configuration allowing only the configured origins, with credentials so that the refresh
   * cookie is sent.
   *
   * @return the CORS configuration source
   */
  @Bean
  public CorsConfigurationSource corsConfigurationSource() {
    CorsConfiguration config = new CorsConfiguration();
    config.setAllowedOrigins(corsProperties.allowedOrigins());
    config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
    config.setAllowedHeaders(
        List.of(
            HttpHeaders.AUTHORIZATION,
            HttpHeaders.CONTENT_TYPE,
            "Idempotency-Key",
            "X-Request-Id",
            "X-Payload-Encrypted",
            "X-Key-Id"));
    config.setExposedHeaders(
        List.of(
            HttpHeaders.LOCATION,
            "X-Request-Id",
            "Retry-After",
            "X-Payload-Encrypted",
            "X-Key-Id"));
    config.setAllowCredentials(true);
    config.setMaxAge(Duration.ofHours(1));
    UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
    source.registerCorsConfiguration("/**", config);
    return source;
  }

  /**
   * Selects the distributed Redis rate-limit store when enabled, or the local Bucket4j store.
   *
   * @return configured rate-limit store
   */
  private RateLimitStore buildRateLimitStore() {
    RateLimitStore local = new InMemoryRateLimitStore(rateLimitProperties.maxTrackedClients());
    StringRedisTemplate redisTemplate = redisTemplateProvider.getIfAvailable();
    if (rateLimitProperties.redisEnabled() && redisTemplate != null) {
      return new RedisRateLimitStore(redisTemplate, local);
    }
    return local;
  }

  /**
   * Configures security response headers.
   *
   * @param headers the headers configurer
   */
  private void configureHeaders(HeadersConfigurer<HttpSecurity> headers) {
    headers
        .contentTypeOptions(c -> {})
        .frameOptions(HeadersConfigurer.FrameOptionsConfig::deny)
        .referrerPolicy(
            r ->
                r.policy(ReferrerPolicyHeaderWriter.ReferrerPolicy.STRICT_ORIGIN_WHEN_CROSS_ORIGIN))
        .contentSecurityPolicy(c -> c.policyDirectives(CONTENT_SECURITY_POLICY));
    if (headersProperties.hstsEnabled()) {
      headers.httpStrictTransportSecurity(
          h -> h.includeSubDomains(true).maxAgeInSeconds(Duration.ofDays(365).toSeconds()));
    } else {
      headers.httpStrictTransportSecurity(HeadersConfigurer.HstsConfig::disable);
    }
  }
}

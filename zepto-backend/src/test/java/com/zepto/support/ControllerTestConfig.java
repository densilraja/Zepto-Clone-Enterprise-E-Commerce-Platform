package com.zepto.support;

import com.zepto.common.web.ProblemDetailFactory;
import com.zepto.config.ClockConfig;
import com.zepto.productimage.storage.StorageProperties;
import com.zepto.security.CorsProperties;
import com.zepto.security.JwtProperties;
import com.zepto.security.JwtService;
import com.zepto.security.RateLimitProperties;
import com.zepto.security.RestAccessDeniedHandler;
import com.zepto.security.RestAuthenticationEntryPoint;
import com.zepto.security.SecurityConfig;
import com.zepto.security.SecurityHeadersProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Import;

/** Beans a controller slice needs from outside the web layer. */
@TestConfiguration(proxyBeanMethods = false)
@EnableConfigurationProperties({
  JwtProperties.class,
  CorsProperties.class,
  SecurityHeadersProperties.class,
  RateLimitProperties.class,
  StorageProperties.class
})
@Import({
  SecurityConfig.class,
  JwtService.class,
  ClockConfig.class,
  ProblemDetailFactory.class,
  RestAuthenticationEntryPoint.class,
  RestAccessDeniedHandler.class
})
public class ControllerTestConfig {}

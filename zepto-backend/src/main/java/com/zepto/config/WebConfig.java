package com.zepto.config;

import com.zepto.productimage.storage.StorageProperties;
import java.nio.file.Path;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Serves locally stored product images under {@code /uploads/**} when the local storage backend is
 * active. In production images are served from the S3-compatible bucket or its CDN instead.
 */
@Configuration
@RequiredArgsConstructor
public class WebConfig implements WebMvcConfigurer {

  private final StorageProperties storageProperties;

  /**
   * Registers the upload directory as a static resource location.
   *
   * @param registry resource handler registry
   */
  @Override
  public void addResourceHandlers(ResourceHandlerRegistry registry) {
    if (storageProperties.type() == StorageProperties.Type.LOCAL) {
      String location =
          Path.of(storageProperties.localDirectory()).toAbsolutePath().toUri().toString();
      registry.addResourceHandler("/uploads/**").addResourceLocations(location);
    }
  }
}

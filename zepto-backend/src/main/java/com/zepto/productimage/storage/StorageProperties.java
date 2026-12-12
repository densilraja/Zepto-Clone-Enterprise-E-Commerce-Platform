package com.zepto.productimage.storage;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * File storage settings ({@code app.storage.*}).
 *
 * @param type backend: {@code LOCAL} (dev, tests) or {@code S3} (production)
 * @param localDirectory directory for the local backend
 * @param publicBaseUrl URL prefix under which stored files are served
 * @param maxImageBytes largest accepted image
 * @param maxImagesPerProduct largest number of images per product
 * @param s3 S3-compatible bucket settings, used when {@code type} is {@code S3}
 */
@Validated
@ConfigurationProperties(prefix = "app.storage")
public record StorageProperties(
    @NotNull Type type,
    @NotBlank String localDirectory,
    @NotBlank String publicBaseUrl,
    @Positive long maxImageBytes,
    @Positive int maxImagesPerProduct,
    S3 s3) {

  /** Storage backends. */
  public enum Type {
    /** Files on the local disk, served by the application under {@code /uploads/**}. */
    LOCAL,
    /** Objects in an S3-compatible bucket (AWS S3, MinIO, Cloudflare R2). */
    S3
  }

  /**
   * S3-compatible bucket settings.
   *
   * @param bucket bucket name
   * @param region AWS region
   * @param endpoint custom endpoint for S3-compatible services, may be blank for AWS
   */
  public record S3(String bucket, String region, String endpoint) {}
}

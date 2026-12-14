package com.zepto.productimage.storage;

import com.zepto.common.exception.StorageException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.retry.annotation.Backoff;
import org.springframework.retry.annotation.Recover;
import org.springframework.retry.annotation.Retryable;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

/**
 * Stores files in an S3-compatible bucket. Credentials come from the default AWS provider chain
 * (environment variables, instance profile, ...); none are configured in this application. Calls
 * are retried with exponential backoff on SDK errors.
 */
@Slf4j
@Service
@ConditionalOnProperty(name = "app.storage.type", havingValue = "S3")
public class S3FileStorageService implements FileStorageService {

  private final S3Client s3;
  private final String bucket;
  private final String publicBaseUrl;

  /**
   * Creates the service.
   *
   * @param s3 S3 client
   * @param properties storage settings
   */
  public S3FileStorageService(S3Client s3, StorageProperties properties) {
    this.s3 = s3;
    this.bucket = properties.s3().bucket();
    this.publicBaseUrl = properties.publicBaseUrl();
  }

  /** {@inheritDoc} */
  @Override
  @Retryable(
      retryFor = SdkException.class,
      maxAttempts = 3,
      backoff = @Backoff(delay = 200, multiplier = 2))
  public String store(String key, byte[] content, String contentType) {
    try {
      s3.putObject(
          PutObjectRequest.builder()
              .bucket(bucket)
              .key(key)
              .contentType(contentType)
              .cacheControl("public, max-age=31536000, immutable")
              .build(),
          RequestBody.fromBytes(content));
    } catch (SdkException ex) {
      log.warn("S3 upload of {} failed: {}", key, ex.getMessage());
      throw ex;
    }
    return publicBaseUrl + "/" + key;
  }

  /** {@inheritDoc} */
  @Override
  @Retryable(
      retryFor = SdkException.class,
      maxAttempts = 3,
      backoff = @Backoff(delay = 200, multiplier = 2))
  public void delete(String key) {
    try {
      s3.deleteObject(DeleteObjectRequest.builder().bucket(bucket).key(key).build());
    } catch (SdkException ex) {
      log.warn("S3 delete of {} failed: {}", key, ex.getMessage());
      throw ex;
    }
  }

  /**
   * Converts exhausted upload retries into a storage error.
   *
   * @param ex last SDK failure
   * @param key object key that failed
   * @param content file bytes
   * @param contentType MIME type
   * @return never returns
   */
  @Recover
  public String recoverStore(SdkException ex, String key, byte[] content, String contentType) {
    throw new StorageException("Could not store the file", ex);
  }

  /**
   * Converts exhausted delete retries into a storage error.
   *
   * @param ex last SDK failure
   * @param key object key that failed
   */
  @Recover
  public void recoverDelete(SdkException ex, String key) {
    throw new StorageException("Could not delete the file", ex);
  }
}

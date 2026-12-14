package com.zepto.productimage.storage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import com.zepto.common.exception.StorageException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.retry.annotation.EnableRetry;
import software.amazon.awssdk.core.exception.SdkClientException;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectResponse;

/** Unit tests for the local and S3 file storage implementations. */
class FileStorageTest {

  @TempDir Path dir;

  private StorageProperties props(StorageProperties.S3 s3) {
    return new StorageProperties(
        StorageProperties.Type.LOCAL, dir.toString(), "http://cdn.test/uploads", 1000, 5, s3);
  }

  @Test
  void localStorageWritesReadsAndDeletes() throws Exception {
    LocalFileStorageService storage = new LocalFileStorageService(props(null));
    String url = storage.store("products/1/a.png", new byte[] {1, 2, 3}, "image/png");
    assertThat(url).isEqualTo("http://cdn.test/uploads/products/1/a.png");
    assertThat(Files.readAllBytes(dir.resolve("products/1/a.png"))).containsExactly(1, 2, 3);

    assertThatThrownBy(() -> storage.store("products/1/a.png", new byte[] {4}, "image/png"))
        .isInstanceOf(StorageException.class);
    storage.delete("products/1/a.png");
    storage.delete("products/1/missing.png");
    assertThat(dir.resolve("products/1/a.png")).doesNotExist();
  }

  @Test
  void localStorageRefusesKeysOutsideItsDirectory() {
    LocalFileStorageService storage = new LocalFileStorageService(props(null));
    assertThatThrownBy(() -> storage.store("../escape.png", new byte[] {1}, "image/png"))
        .isInstanceOf(StorageException.class)
        .hasMessage("Invalid storage key");
    assertThatThrownBy(() -> storage.delete("../../etc/passwd"))
        .isInstanceOf(StorageException.class);
  }

  @Test
  void s3StoragePutsAndDeletesObjects() {
    S3Client s3 = mock(S3Client.class);
    given(s3.putObject(any(PutObjectRequest.class), any(RequestBody.class)))
        .willReturn(PutObjectResponse.builder().build());
    S3FileStorageService storage =
        new S3FileStorageService(s3, props(new StorageProperties.S3("bucket", "ap-south-1", "")));

    assertThat(storage.store("k.png", new byte[] {1}, "image/png"))
        .isEqualTo("http://cdn.test/uploads/k.png");
    storage.delete("k.png");
    verify(s3).deleteObject(any(DeleteObjectRequest.class));
  }

  @Test
  void s3FailuresPropagateForRetryAndRecoverAsStorageExceptions() {
    S3Client s3 = mock(S3Client.class);
    SdkException boom = SdkClientException.create("boom");
    given(s3.putObject(any(PutObjectRequest.class), any(RequestBody.class))).willThrow(boom);
    willThrow(boom).given(s3).deleteObject(any(DeleteObjectRequest.class));
    S3FileStorageService storage =
        new S3FileStorageService(s3, props(new StorageProperties.S3("bucket", "ap-south-1", null)));

    assertThatThrownBy(() -> storage.store("k", new byte[] {1}, "image/png")).isSameAs(boom);
    assertThatThrownBy(() -> storage.delete("k")).isSameAs(boom);
    assertThatThrownBy(() -> storage.recoverStore(boom, "k", new byte[] {1}, "image/png"))
        .isInstanceOf(StorageException.class)
        .hasCause(boom);
    assertThatThrownBy(() -> storage.recoverDelete(boom, "k"))
        .isInstanceOf(StorageException.class)
        .hasCause(boom);
  }

  @Test
  void s3OperationsRetryBeforeRecovering() {
    S3Client s3 = mock(S3Client.class);
    given(s3.putObject(any(PutObjectRequest.class), any(RequestBody.class)))
        .willThrow(SdkClientException.create("transient"));
    willThrow(SdkClientException.create("transient"))
        .given(s3)
        .deleteObject(any(DeleteObjectRequest.class));
    try (var context = new AnnotationConfigApplicationContext()) {
      context.register(RetryConfig.class);
      context.registerBean(
          FileStorageService.class,
          () ->
              new S3FileStorageService(
                  s3, props(new StorageProperties.S3("bucket", "ap-south-1", null))));
      context.refresh();
      FileStorageService storage = context.getBean(FileStorageService.class);

      assertThatThrownBy(() -> storage.store("k", new byte[] {1}, "image/png"))
          .isInstanceOf(StorageException.class);
      assertThatThrownBy(() -> storage.delete("k")).isInstanceOf(StorageException.class);
      verify(s3, times(3)).putObject(any(PutObjectRequest.class), any(RequestBody.class));
      verify(s3, times(3)).deleteObject(any(DeleteObjectRequest.class));
    }
  }

  /** Enables Spring Retry proxies for the S3 retry test. */
  @EnableRetry
  static class RetryConfig {}

  @Test
  void s3ClientHonoursCustomEndpoints() {
    S3ClientConfig config = new S3ClientConfig();
    try (S3Client aws = config.s3Client(props(new StorageProperties.S3("b", "ap-south-1", "")));
        S3Client minio =
            config.s3Client(
                props(new StorageProperties.S3("b", "us-east-1", "http://localhost:9000")))) {
      assertThat(aws).isNotNull();
      assertThat(minio).isNotNull();
    }
  }
}

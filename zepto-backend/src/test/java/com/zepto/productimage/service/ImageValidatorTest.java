package com.zepto.productimage.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.zepto.common.exception.InvalidFileException;
import com.zepto.productimage.service.ImageValidator.ImageType;
import com.zepto.productimage.storage.StorageProperties;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

/** Unit tests for {@link ImageValidator} content-type and size checks. */
class ImageValidatorTest {

  private final ImageValidator validator =
      new ImageValidator(
          new StorageProperties(StorageProperties.Type.LOCAL, "/tmp", "http://x", 2048, 5, null));

  @Test
  void detectsSupportedFormatsByMagicBytes() {
    assertThat(validator.validate(new byte[] {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 0}))
        .isEqualTo(ImageType.JPEG);
    assertThat(
            validator.validate(new byte[] {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n', 0}))
        .isEqualTo(ImageType.PNG);
    assertThat(validator.validate("RIFF\0\0\0\0WEBPVP8 ".getBytes(StandardCharsets.US_ASCII)))
        .isEqualTo(ImageType.WEBP);
    assertThat(ImageType.WEBP.mimeType()).isEqualTo("image/webp");
    assertThat(ImageType.JPEG.extension()).isEqualTo("jpg");
  }

  @Test
  void rejectsEmptyLargeAndUnknownFiles() {
    assertThatThrownBy(() -> validator.validate(null)).isInstanceOf(InvalidFileException.class);
    assertThatThrownBy(() -> validator.validate(new byte[0]))
        .isInstanceOf(InvalidFileException.class);
    assertThatThrownBy(() -> validator.validate(new byte[4096]))
        .hasMessageContaining("larger than 2 KB");
    assertThatThrownBy(() -> validator.validate("GIF89a".getBytes(StandardCharsets.US_ASCII)))
        .hasMessageContaining("Only JPEG, PNG and WebP");
    assertThatThrownBy(
            () -> validator.validate("RIFF\0\0\0\0WAVE".getBytes(StandardCharsets.US_ASCII)))
        .isInstanceOf(InvalidFileException.class);
    assertThatThrownBy(() -> validator.validate("RIFF".getBytes(StandardCharsets.US_ASCII)))
        .isInstanceOf(InvalidFileException.class);
  }
}

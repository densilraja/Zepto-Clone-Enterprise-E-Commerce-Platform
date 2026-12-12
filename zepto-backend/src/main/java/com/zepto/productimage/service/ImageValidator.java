package com.zepto.productimage.service;

import com.zepto.common.exception.InvalidFileException;
import com.zepto.productimage.storage.StorageProperties;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Validates uploaded images by size and by their actual bytes (magic numbers), not by the
 * client-supplied content type or file name. Accepts JPEG, PNG and WebP.
 */
@Component
@RequiredArgsConstructor
public class ImageValidator {

  private static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF};
  private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'};
  private static final byte[] RIFF = "RIFF".getBytes(StandardCharsets.US_ASCII);
  private static final byte[] WEBP = "WEBP".getBytes(StandardCharsets.US_ASCII);

  private final StorageProperties properties;

  /**
   * Checks the file and detects its type.
   *
   * @param content file bytes
   * @return the detected image type
   * @throws InvalidFileException if the file is empty, too large or not a supported image
   */
  public ImageType validate(byte[] content) {
    if (content == null || content.length == 0) {
      throw new InvalidFileException("File is empty");
    }
    if (content.length > properties.maxImageBytes()) {
      throw new InvalidFileException(
          "File is larger than " + properties.maxImageBytes() / 1024 + " KB");
    }
    return detect(content);
  }

  /**
   * Detects the image type from the leading bytes.
   *
   * @param content file bytes
   * @return the type
   */
  private static ImageType detect(byte[] content) {
    if (startsWith(content, JPEG, 0)) {
      return ImageType.JPEG;
    }
    if (startsWith(content, PNG, 0)) {
      return ImageType.PNG;
    }
    if (startsWith(content, RIFF, 0) && startsWith(content, WEBP, 8)) {
      return ImageType.WEBP;
    }
    throw new InvalidFileException("Only JPEG, PNG and WebP images are accepted");
  }

  /**
   * Tells whether {@code content} contains {@code prefix} at {@code offset}.
   *
   * @param content bytes to inspect
   * @param prefix expected bytes
   * @param offset start position
   * @return {@code true} on a match
   */
  private static boolean startsWith(byte[] content, byte[] prefix, int offset) {
    return content.length >= offset + prefix.length
        && Arrays.equals(content, offset, offset + prefix.length, prefix, 0, prefix.length);
  }

  /** Supported image types with their MIME type and file extension. */
  public enum ImageType {
    /** JPEG image. */
    JPEG("image/jpeg", "jpg"),
    /** PNG image. */
    PNG("image/png", "png"),
    /** WebP image. */
    WEBP("image/webp", "webp");

    private final String mimeType;
    private final String extension;

    /**
     * Creates a type.
     *
     * @param mimeType MIME type
     * @param extension file extension without dot
     */
    ImageType(String mimeType, String extension) {
      this.mimeType = mimeType;
      this.extension = extension;
    }

    /**
     * Returns the MIME type.
     *
     * @return the MIME type
     */
    public String mimeType() {
      return mimeType;
    }

    /**
     * Returns the file extension.
     *
     * @return extension without dot
     */
    public String extension() {
      return extension;
    }
  }
}

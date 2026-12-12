package com.zepto.productimage.storage;

import com.zepto.common.exception.StorageException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

/**
 * Stores files on the local disk under {@code app.storage.local-directory}. Intended for
 * development and tests. Every resolved path is checked to stay inside the root directory.
 */
@Slf4j
@Service
@ConditionalOnProperty(name = "app.storage.type", havingValue = "LOCAL", matchIfMissing = true)
public class LocalFileStorageService implements FileStorageService {

  private final Path root;
  private final String publicBaseUrl;

  /**
   * Creates the service.
   *
   * @param properties storage settings
   */
  public LocalFileStorageService(StorageProperties properties) {
    this.root = Path.of(properties.localDirectory()).toAbsolutePath().normalize();
    this.publicBaseUrl = properties.publicBaseUrl();
  }

  /** {@inheritDoc} */
  @Override
  public String store(String key, byte[] content, String contentType) {
    Path target = resolve(key);
    try {
      Path parent = target.getParent();
      if (parent != null) {
        Files.createDirectories(parent);
      }
      Files.write(target, content, StandardOpenOption.CREATE_NEW);
    } catch (IOException ex) {
      throw new StorageException("Could not store the file", ex);
    }
    log.debug("Stored {} ({} bytes)", key, content.length);
    return publicBaseUrl + "/" + key;
  }

  /** {@inheritDoc} */
  @Override
  public void delete(String key) {
    try {
      Files.deleteIfExists(resolve(key));
    } catch (IOException ex) {
      throw new StorageException("Could not delete the file", ex);
    }
  }

  /**
   * Resolves a key below the root and rejects anything that escapes it.
   *
   * @param key storage key
   * @return the absolute path
   */
  private Path resolve(String key) {
    Path target = root.resolve(key).normalize();
    if (!target.startsWith(root)) {
      throw new StorageException("Invalid storage key", null);
    }
    return target;
  }
}

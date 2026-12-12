package com.zepto.productimage.storage;

/**
 * Stores and deletes binary files. Implementations must never derive paths or keys from
 * client-supplied names.
 */
public interface FileStorageService {

  /**
   * Stores bytes under a key.
   *
   * @param key server-generated key, for example {@code products/12/0f3a.png}
   * @param content file content
   * @param contentType MIME type
   * @return public URL of the stored file
   * @throws com.zepto.common.exception.StorageException if storing fails
   */
  String store(String key, byte[] content, String contentType);

  /**
   * Deletes a stored file. Missing files are ignored.
   *
   * @param key key used when storing
   * @throws com.zepto.common.exception.StorageException if deletion fails
   */
  void delete(String key);
}

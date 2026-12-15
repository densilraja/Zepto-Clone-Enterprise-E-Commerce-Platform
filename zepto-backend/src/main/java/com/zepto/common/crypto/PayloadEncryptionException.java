package com.zepto.common.crypto;

import com.zepto.common.exception.BusinessException;
import com.zepto.common.exception.ErrorCode;

/** Thrown when an encrypted HTTP payload cannot be decrypted or authenticated. */
public class PayloadEncryptionException extends BusinessException {

  /**
   * Creates an encryption exception with a client-safe message.
   *
   * @param message client-safe explanation
   */
  public PayloadEncryptionException(String message) {
    super(ErrorCode.MALFORMED_REQUEST, message);
  }

  /**
   * Creates an encryption exception with a client-safe message and root cause.
   *
   * @param message client-safe explanation
   * @param cause underlying cryptographic failure
   */
  public PayloadEncryptionException(String message, Throwable cause) {
    super(ErrorCode.MALFORMED_REQUEST, message, cause);
  }
}

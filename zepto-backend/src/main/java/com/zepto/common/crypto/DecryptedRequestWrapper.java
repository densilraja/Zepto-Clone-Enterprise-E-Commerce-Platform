package com.zepto.common.crypto;

import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

/** Wraps an {@link HttpServletRequest} with a decrypted UTF-8 JSON body. */
final class DecryptedRequestWrapper extends HttpServletRequestWrapper {

  private final byte[] decryptedBody;

  /**
   * Creates a wrapper over the original request with decrypted body bytes.
   *
   * @param request original HTTP request
   * @param decryptedBody decrypted UTF-8 JSON bytes
   */
  DecryptedRequestWrapper(HttpServletRequest request, byte[] decryptedBody) {
    super(request);
    this.decryptedBody = decryptedBody.clone();
  }

  /** {@inheritDoc} */
  @Override
  public ServletInputStream getInputStream() {
    ByteArrayInputStream stream = new ByteArrayInputStream(decryptedBody);
    return new ServletInputStream() {
      @Override
      public boolean isFinished() {
        return stream.available() == 0;
      }

      @Override
      public boolean isReady() {
        return true;
      }

      @Override
      public void setReadListener(ReadListener readListener) {
        // Synchronous servlet I/O only.
      }

      @Override
      public int read() {
        return stream.read();
      }
    };
  }

  /** {@inheritDoc} */
  @Override
  public BufferedReader getReader() throws IOException {
    return new BufferedReader(new InputStreamReader(getInputStream(), StandardCharsets.UTF_8));
  }

  /** {@inheritDoc} */
  @Override
  public int getContentLength() {
    return decryptedBody.length;
  }

  /** {@inheritDoc} */
  @Override
  public long getContentLengthLong() {
    return decryptedBody.length;
  }
}

package com.zepto.notification.channel;

/** Sends plain-text email. */
public interface EmailSender {

  /**
   * Sends one email. Implementations retry transient failures and never throw on delivery failure;
   * they log and count it instead.
   *
   * @param to recipient address
   * @param subject subject line
   * @param body plain-text body
   */
  void send(String to, String subject, String body);
}

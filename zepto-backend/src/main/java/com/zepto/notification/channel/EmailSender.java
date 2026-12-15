package com.zepto.notification.channel;

/** Sends plain-text and multipart HTML emails. */
public interface EmailSender {

  /**
   * Sends one plain-text email. Implementations retry transient failures and never throw on
   * delivery failure; they log and count it instead.
   *
   * @param to recipient address
   * @param subject subject line
   * @param body plain-text body
   */
  void send(String to, String subject, String body);

  /**
   * Sends one multipart email with both a plain-text fallback and a branded HTML body.
   *
   * @param to recipient address
   * @param subject subject line
   * @param textBody plain-text fallback body
   * @param htmlBody HTML body
   */
  default void sendHtml(String to, String subject, String textBody, String htmlBody) {
    send(to, subject, textBody);
  }
}

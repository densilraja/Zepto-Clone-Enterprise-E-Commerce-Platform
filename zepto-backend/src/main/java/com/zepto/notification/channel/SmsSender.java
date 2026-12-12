package com.zepto.notification.channel;

/** Sends SMS messages. */
public interface SmsSender {

  /**
   * Sends one SMS. Implementations never throw on delivery failure.
   *
   * @param phone 10-digit Indian mobile number
   * @param text message text
   */
  void send(String phone, String text);
}

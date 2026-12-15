package com.zepto.notification.channel;

import com.zepto.common.logging.MaskingUtils;
import com.zepto.notification.NotificationProperties;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import java.nio.charset.StandardCharsets;
import lombok.extern.slf4j.Slf4j;
import org.springframework.mail.MailException;
import org.springframework.mail.MailPreparationException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.retry.annotation.Backoff;
import org.springframework.retry.annotation.Recover;
import org.springframework.retry.annotation.Retryable;
import org.springframework.stereotype.Component;

/** {@link EmailSender} over SMTP with three attempts and exponential backoff. */
@Slf4j
@Component
public class SmtpEmailSender implements EmailSender {

  private final JavaMailSender mailSender;
  private final NotificationProperties properties;
  private final Counter failures;

  /**
   * Creates the sender.
   *
   * @param mailSender Spring's mail sender
   * @param properties notification settings
   * @param meterRegistry metrics registry
   */
  public SmtpEmailSender(
      JavaMailSender mailSender, NotificationProperties properties, MeterRegistry meterRegistry) {
    this.mailSender = mailSender;
    this.properties = properties;
    this.failures = meterRegistry.counter("zepto.notifications.email.failures");
  }

  /** {@inheritDoc} */
  @Override
  @Retryable(
      retryFor = MailException.class,
      maxAttempts = 3,
      backoff = @Backoff(delay = 500, multiplier = 2))
  public void send(String to, String subject, String body) {
    if (!properties.emailEnabled()) {
      log.debug("Email disabled; skipped '{}' to {}", subject, MaskingUtils.maskEmail(to));
      return;
    }
    SimpleMailMessage message = new SimpleMailMessage();
    message.setFrom(properties.fromAddress());
    message.setTo(to);
    message.setSubject(subject);
    message.setText(body);
    mailSender.send(message);
    log.info("Email '{}' sent to {}", subject, MaskingUtils.maskEmail(to));
  }

  /** {@inheritDoc} */
  @Override
  @Retryable(
      retryFor = MailException.class,
      maxAttempts = 3,
      backoff = @Backoff(delay = 500, multiplier = 2))
  public void sendHtml(String to, String subject, String textBody, String htmlBody) {
    if (!properties.emailEnabled()) {
      log.debug("Email disabled; skipped '{}' to {}", subject, MaskingUtils.maskEmail(to));
      return;
    }
    MimeMessage mimeMessage = mailSender.createMimeMessage();
    try {
      MimeMessageHelper helper =
          new MimeMessageHelper(mimeMessage, true, StandardCharsets.UTF_8.name());
      helper.setFrom(properties.fromAddress());
      helper.setTo(to);
      helper.setSubject(subject);
      helper.setText(textBody, htmlBody);
    } catch (MessagingException ex) {
      throw new MailPreparationException("Failed to build multipart email", ex);
    }
    mailSender.send(mimeMessage);
    log.info("HTML email '{}' sent to {}", subject, MaskingUtils.maskEmail(to));
  }

  /**
   * Called when every plain-text send attempt failed: logs and counts the failure.
   *
   * @param ex the last failure
   * @param to recipient address
   * @param subject subject line
   * @param body plain-text body
   */
  @Recover
  public void recover(MailException ex, String to, String subject, String body) {
    failures.increment();
    log.error(
        "Email '{}' to {} failed after retries: {}",
        subject,
        MaskingUtils.maskEmail(to),
        ex.getMessage());
  }

  /**
   * Called when every HTML send attempt failed: logs and counts the failure.
   *
   * @param ex the last failure
   * @param to recipient address
   * @param subject subject line
   * @param textBody plain-text fallback body
   * @param htmlBody HTML body
   */
  @Recover
  public void recoverHtml(
      MailException ex, String to, String subject, String textBody, String htmlBody) {
    failures.increment();
    log.error(
        "HTML email '{}' to {} failed after retries: {}",
        subject,
        MaskingUtils.maskEmail(to),
        ex.getMessage());
  }
}

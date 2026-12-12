package com.zepto.notification.channel;

import com.zepto.common.logging.MaskingUtils;
import com.zepto.notification.NotificationProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.stereotype.Component;

/**
 * Placeholder {@link SmsSender} that only logs the masked number. Replace it with a bean for a real
 * SMS provider; this one steps aside when another {@link SmsSender} bean exists.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnMissingBean(value = SmsSender.class, ignored = LoggingSmsSender.class)
public class LoggingSmsSender implements SmsSender {

  private final NotificationProperties properties;

  /** {@inheritDoc} */
  @Override
  public void send(String phone, String text) {
    if (properties.smsEnabled()) {
      log.info("SMS to {} ({} chars)", MaskingUtils.maskPhone(phone), text.length());
    }
  }
}

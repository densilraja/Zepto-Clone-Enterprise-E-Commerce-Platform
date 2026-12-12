package com.zepto.notification;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Notification settings ({@code app.notification}).
 *
 * @param emailEnabled whether emails are sent
 * @param smsEnabled whether SMS messages are sent (the default sender only logs them)
 * @param fromAddress sender address of outgoing email
 * @param supportAddress address shown to customers for help
 */
@ConfigurationProperties(prefix = "app.notification")
public record NotificationProperties(
    boolean emailEnabled, boolean smsEnabled, String fromAddress, String supportAddress) {}

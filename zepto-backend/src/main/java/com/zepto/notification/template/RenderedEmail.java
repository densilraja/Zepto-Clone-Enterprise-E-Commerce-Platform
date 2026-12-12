package com.zepto.notification.template;

/**
 * A rendered email.
 *
 * @param subject subject line
 * @param body plain-text body
 */
public record RenderedEmail(String subject, String body) {}

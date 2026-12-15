package com.zepto.notification.template;

/**
 * A rendered email containing subject, plain-text fallback, and branded HTML body.
 *
 * @param subject subject line
 * @param body plain-text body
 * @param htmlBody branded HTML body
 */
public record RenderedEmail(String subject, String body, String htmlBody) {}

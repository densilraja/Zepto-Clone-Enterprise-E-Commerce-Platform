package com.zepto.common.web;

/**
 * One field-level validation failure inside the {@code errors} array of a 400 problem response.
 *
 * @param field name of the invalid field or parameter, using the JSON property path
 * @param message human-readable reason
 * @param rejectedValue the rejected value, omitted for sensitive fields such as passwords
 */
public record FieldErrorDetail(String field, String message, Object rejectedValue) {}

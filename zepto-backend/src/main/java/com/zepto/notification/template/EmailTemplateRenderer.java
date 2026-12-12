package com.zepto.notification.template;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.EnumMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

/**
 * Loads every {@link EmailTemplate} once at startup and fills {@code {{name}}} placeholders.
 * Missing templates fail startup rather than the first send.
 */
@Component
public class EmailTemplateRenderer {

  private static final Pattern PLACEHOLDER = Pattern.compile("\\{\\{(\\w+)}}");
  private static final String SUBJECT_PREFIX = "Subject:";

  private final Map<EmailTemplate, String> templates = new EnumMap<>(EmailTemplate.class);

  /** Loads all templates. */
  public EmailTemplateRenderer() {
    for (EmailTemplate template : EmailTemplate.values()) {
      templates.put(template, load(template.location()));
    }
  }

  /**
   * Renders a template.
   *
   * @param template the template
   * @param values placeholder values; unknown placeholders are left empty
   * @return subject and body
   */
  public RenderedEmail render(EmailTemplate template, Map<String, String> values) {
    String filled = fill(templates.get(template), values);
    int split = filled.indexOf('\n');
    String subject = filled.substring(0, split).replaceFirst(SUBJECT_PREFIX, "").trim();
    String body = filled.substring(split + 1).stripLeading();
    return new RenderedEmail(subject, body);
  }

  /**
   * Replaces placeholders.
   *
   * @param text template text
   * @param values placeholder values
   * @return the filled text
   */
  private static String fill(String text, Map<String, String> values) {
    Matcher matcher = PLACEHOLDER.matcher(text);
    StringBuilder out = new StringBuilder();
    while (matcher.find()) {
      String value = values.getOrDefault(matcher.group(1), "");
      matcher.appendReplacement(out, Matcher.quoteReplacement(value));
    }
    matcher.appendTail(out);
    return out.toString();
  }

  /**
   * Reads a classpath resource.
   *
   * @param location classpath location
   * @return the content
   * @throws UncheckedIOException if the template cannot be read
   * @throws IllegalStateException if the template has no subject line
   */
  private static String load(String location) {
    try (InputStream in = new ClassPathResource(location).getInputStream()) {
      String text = new String(in.readAllBytes(), StandardCharsets.UTF_8).replace("\r\n", "\n");
      if (!text.startsWith(SUBJECT_PREFIX) || text.indexOf('\n') < 0) {
        throw new IllegalStateException("Template " + location + " must start with a Subject line");
      }
      return text;
    } catch (IOException ex) {
      throw new UncheckedIOException("Cannot read email template " + location, ex);
    }
  }
}

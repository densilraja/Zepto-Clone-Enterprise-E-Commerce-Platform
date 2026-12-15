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
import org.springframework.web.util.HtmlUtils;

/**
 * Loads every {@link EmailTemplate} (plain-text and HTML) and the shared {@code base-layout.html}
 * once at startup, filling {@code {{name}}} placeholders. Missing templates fail startup rather
 * than the first send.
 */
@Component
public class EmailTemplateRenderer {

  private static final String BASE_LAYOUT_LOCATION = "templates/email/base-layout.html";
  private static final Pattern PLACEHOLDER = Pattern.compile("\\{\\{(\\w+)}}");
  private static final String SUBJECT_PREFIX = "Subject:";

  private final String baseLayout;
  private final Map<EmailTemplate, String> textTemplates = new EnumMap<>(EmailTemplate.class);
  private final Map<EmailTemplate, String> htmlTemplates = new EnumMap<>(EmailTemplate.class);

  /** Loads all plain-text templates, HTML fragments, and the shared HTML base layout. */
  public EmailTemplateRenderer() {
    this.baseLayout = loadRaw(BASE_LAYOUT_LOCATION);
    for (EmailTemplate template : EmailTemplate.values()) {
      textTemplates.put(template, loadText(template.location()));
      htmlTemplates.put(template, loadRaw(template.htmlLocation()));
    }
  }

  /**
   * Renders a template into subject, plain-text body, and branded HTML body.
   *
   * @param template the template
   * @param values placeholder values; unknown placeholders are left empty
   * @return rendered email
   */
  public RenderedEmail render(EmailTemplate template, Map<String, String> values) {
    String filledText = fill(textTemplates.get(template), values, false);
    int split = filledText.indexOf('\n');
    String subject = filledText.substring(0, split).replaceFirst(SUBJECT_PREFIX, "").trim();
    String textBody = filledText.substring(split + 1).stripLeading();

    String contentHtml = fill(htmlTemplates.get(template), values, true);
    String htmlBody =
        baseLayout
            .replace("{{title}}", HtmlUtils.htmlEscape(subject))
            .replace("{{badge}}", HtmlUtils.htmlEscape(template.badge()))
            .replace("{{heading}}", HtmlUtils.htmlEscape(template.heading()))
            .replace(
                "{{supportAddress}}",
                HtmlUtils.htmlEscape(values.getOrDefault("supportAddress", "")))
            .replace("{{content}}", contentHtml);
    return new RenderedEmail(subject, textBody, htmlBody);
  }

  /**
   * Replaces placeholders, optionally HTML-escaping values to prevent markup injection.
   *
   * @param text template text
   * @param values placeholder values
   * @param escapeHtml whether to HTML-escape substituted values
   * @return the filled text
   */
  private static String fill(String text, Map<String, String> values, boolean escapeHtml) {
    Matcher matcher = PLACEHOLDER.matcher(text);
    StringBuilder out = new StringBuilder();
    while (matcher.find()) {
      String raw = values.getOrDefault(matcher.group(1), "");
      String value = escapeHtml ? HtmlUtils.htmlEscape(raw) : raw;
      matcher.appendReplacement(out, Matcher.quoteReplacement(value));
    }
    matcher.appendTail(out);
    return out.toString();
  }

  /**
   * Reads a plain-text classpath template and validates its {@code Subject:} header.
   *
   * @param location classpath location
   * @return the content
   * @throws UncheckedIOException if the template cannot be read
   * @throws IllegalStateException if the template has no subject line
   */
  private static String loadText(String location) {
    String text = loadRaw(location);
    if (!text.startsWith(SUBJECT_PREFIX) || text.indexOf('\n') < 0) {
      throw new IllegalStateException("Template " + location + " must start with a Subject line");
    }
    return text;
  }

  /**
   * Reads a UTF-8 classpath resource and normalizes CRLF line endings.
   *
   * @param location classpath location
   * @return the content
   * @throws UncheckedIOException if the template cannot be read
   */
  private static String loadRaw(String location) {
    try (InputStream in = new ClassPathResource(location).getInputStream()) {
      return new String(in.readAllBytes(), StandardCharsets.UTF_8).replace("\r\n", "\n");
    } catch (IOException ex) {
      throw new UncheckedIOException("Cannot read email template " + location, ex);
    }
  }
}

package com.zepto.config;

import com.zepto.common.exception.ErrorCode;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import java.util.Arrays;
import java.util.stream.Collectors;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.info.BuildProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** OpenAPI metadata, the bearer security scheme and the list of error codes. */
@Configuration
public class OpenApiConfig {

  /** Name of the bearer-token security scheme referenced by secured operations. */
  public static final String BEARER_SCHEME = "bearerAuth";

  /**
   * Builds the OpenAPI document header.
   *
   * @param buildProperties build information, when available
   * @return the OpenAPI model
   */
  @Bean
  public OpenAPI zeptoOpenApi(ObjectProvider<BuildProperties> buildProperties) {
    String version =
        buildProperties.getIfAvailable() == null
            ? "dev"
            : buildProperties.getIfAvailable().getVersion();
    String errorCodes =
        Arrays.stream(ErrorCode.values())
            .map(c -> "* `" + c.name() + "` (" + c.getStatus().value() + "): " + c.getTitle())
            .collect(Collectors.joining("\n"));
    return new OpenAPI()
        .info(
            new Info()
                .title("Zepto Clone API")
                .version(version)
                .description(
                    "Quick-commerce API for customers, vendors, delivery partners and admins.\n\n"
                        + "Errors use RFC 9457 `application/problem+json` with `errorCode`, "
                        + "`timestamp` and `traceId`. Error codes:\n\n"
                        + errorCodes)
                .contact(new Contact().name("Zepto Clone maintainers"))
                .license(new License().name("MIT").url("https://opensource.org/licenses/MIT")))
        .addSecurityItem(new SecurityRequirement().addList(BEARER_SCHEME))
        .components(
            new Components()
                .addSecuritySchemes(
                    BEARER_SCHEME,
                    new SecurityScheme()
                        .name(BEARER_SCHEME)
                        .type(SecurityScheme.Type.HTTP)
                        .scheme("bearer")
                        .bearerFormat("JWT")));
  }
}

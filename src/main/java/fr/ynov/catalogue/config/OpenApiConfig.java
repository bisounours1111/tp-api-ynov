package fr.ynov.catalogue.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Contrat OpenAPI : /v3/api-docs (JSON), /v3/api-docs.yaml, interface sur /swagger-ui.html.
 */
@Configuration
public class OpenApiConfig {

    @Bean
    OpenAPI catalogueOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("Catalogue API")
                        .version("v1")
                        .description("Catalogue de produits. Les erreurs suivent RFC 9457 (application/problem+json)."))
                .components(new Components().addSecuritySchemes("basicAuth",
                        new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("basic")));
    }
}

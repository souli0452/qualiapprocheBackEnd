package com.qualiapproche.common.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI customOpenAPI() {
        final String securitySchemeName = "bearerAuth";
        return new OpenAPI()
                .addSecurityItem(new SecurityRequirement().addList(securitySchemeName))
                .components(new Components()
                        .addSecuritySchemes(securitySchemeName,
                                new SecurityScheme()
                                        .name(securitySchemeName)
                                        .type(SecurityScheme.Type.HTTP)
                                        .scheme("bearer")
                                        .bearerFormat("JWT")
                        )
                )
                .info(new Info()
                        .title("quali-sira API")
                        .version("1.0")
                        .description("""
                                Toute réponse porte une enveloppe : le contenu utile est sous « data ». Une liste y devient une page, \
                                dont les éléments sont sous « data.content » ; sans « size », elle en rend dix.

                                Un refus porte dans « message » ce qu'il faut corriger. Les étapes d'un dossier (soumettre, valider, \
                                rejeter…) se franchissent dans workflow-service ; les autres modules en publient l'état.
                                """)
                        .license(new License().name("Apache 2.0").url("http://springdoc.org")));
    }
}

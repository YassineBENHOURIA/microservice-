package com.groupify.analytics.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Documentation Swagger : http://localhost:8085/swagger-ui.html
 * Bouton "Authorize" :
 *  - profil "local" : renseigner X-User-Id (ex. teacher1) et X-User-Roles (ex. TEACHER) ;
 *  - profil Keycloak : coller un jeton JWT dans "bearerAuth".
 */
@Configuration
public class OpenApiConfig {

    @Bean
    OpenAPI analyticsOpenApi() {
        return new OpenAPI()
                .info(new Info().title("Analytics Service").version("0.0.1")
                        .description("Microservice 6 de Groupify : indicateurs d'équilibre et d'engagement, rapports, contributions."))
                .components(new Components()
                        .addSecuritySchemes("X-User-Id", header("X-User-Id", "Mode démo (profil local) : identifiant, ex. teacher1"))
                        .addSecuritySchemes("X-User-Roles", header("X-User-Roles", "Mode démo (profil local) : rôle, ex. TEACHER ou ADMIN"))
                        .addSecuritySchemes("bearerAuth", new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")
                                .description("Mode Keycloak : jeton JWT")))
                .addSecurityItem(new SecurityRequirement().addList("X-User-Id").addList("X-User-Roles"))
                .addSecurityItem(new SecurityRequirement().addList("bearerAuth"));
    }

    private static SecurityScheme header(String name, String description) {
        return new SecurityScheme().type(SecurityScheme.Type.APIKEY).in(SecurityScheme.In.HEADER).name(name).description(description);
    }
}

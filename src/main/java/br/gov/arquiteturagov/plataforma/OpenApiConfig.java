package br.gov.arquiteturagov.plataforma;

import org.springframework.context.annotation.Configuration;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import io.swagger.v3.oas.annotations.security.SecuritySchemes;

/** Documentação da API em {@code /swagger-ui.html}, com autenticação por JWT. */
@Configuration
@OpenAPIDefinition(
        info = @Info(title = "Arquitetura Gov", version = "1.0.0",
                description = "API modular de referência para sistemas administrativos de órgãos públicos"),
        security = { @SecurityRequirement(name = "jwt") })
@SecuritySchemes({
        @SecurityScheme(name = "jwt", type = SecuritySchemeType.HTTP, scheme = "bearer", bearerFormat = "JWT")
})
public class OpenApiConfig {
}

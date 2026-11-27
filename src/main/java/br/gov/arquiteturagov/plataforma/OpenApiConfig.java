package br.gov.arquiteturagov.plataforma;

import org.springframework.context.annotation.Configuration;

import br.gov.arquiteturagov.plataforma.seguranca.FiltroUnidadeAtiva;
import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeIn;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import io.swagger.v3.oas.annotations.security.SecuritySchemes;

/** Documentação da API em {@code /swagger-ui.html}, com autenticação por JWT e unidade ativa. */
@Configuration
@OpenAPIDefinition(
        info = @Info(title = "Arquitetura Gov", version = "1.0.0",
                description = "API modular de referência para sistemas administrativos de órgãos públicos"),
        security = { @SecurityRequirement(name = "jwt"), @SecurityRequirement(name = "unidade") })
@SecuritySchemes({
        @SecurityScheme(name = "jwt", type = SecuritySchemeType.HTTP, scheme = "bearer", bearerFormat = "JWT"),
        @SecurityScheme(name = "unidade", type = SecuritySchemeType.APIKEY, in = SecuritySchemeIn.HEADER,
                paramName = FiltroUnidadeAtiva.CABECALHO,
                description = "Unidade em que o usuário está atuando; vazio para agir como cidadão")
})
public class OpenApiConfig {
}

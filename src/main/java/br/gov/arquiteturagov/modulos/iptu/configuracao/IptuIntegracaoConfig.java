package br.gov.arquiteturagov.modulos.iptu.configuracao;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.web.reactive.function.client.WebClient;

import br.gov.arquiteturagov.modulos.iptu.integracao.EmissorGuiasGateway;
import br.gov.arquiteturagov.modulos.iptu.integracao.EmissorGuiasHttp;
import br.gov.arquiteturagov.modulos.iptu.integracao.EmissorGuiasSimulado;
import lombok.extern.slf4j.Slf4j;

/**
 * Escolhe a implementação do emissor de guias. Em produção, uma integração obrigatória sem configuração
 * impede a aplicação de subir, em vez de passar despercebida.
 */
@Slf4j
@Configuration
public class IptuIntegracaoConfig {

    @Bean
    EmissorGuiasGateway emissorGuias(PropriedadesIptu propriedades, Environment ambiente,
            ObjectProvider<WebClient.Builder> web) {
        PropriedadesIptu.EmissorGuias config = propriedades.emissorGuias();
        boolean producao = ambiente.acceptsProfiles(Profiles.of("producao"));
        if (config.modo() == PropriedadesIptu.Modo.SIMULADO) {
            if (producao) {
                throw new IllegalStateException("Emissor de guias simulado não é permitido no perfil producao");
            }
            log.warn("Emissor de guias SIMULADO em uso");
            return new EmissorGuiasSimulado();
        }
        if (config.url() == null || config.url().isBlank()) {
            throw new IllegalStateException("Configure app.iptu.emissor-guias.url");
        }
        return new EmissorGuiasHttp(web.getIfAvailable(WebClient::builder), config.url(), config.tempoLimite());
    }
}

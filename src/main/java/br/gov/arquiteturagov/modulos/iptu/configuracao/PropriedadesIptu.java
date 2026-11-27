package br.gov.arquiteturagov.modulos.iptu.configuracao;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configurações do módulo IPTU ({@code app.iptu}).
 *
 * @param emissorGuias integração com o banco arrecadador
 */
@ConfigurationProperties("app.iptu")
public record PropriedadesIptu(EmissorGuias emissorGuias) {

    public PropriedadesIptu {
        emissorGuias = emissorGuias == null ? new EmissorGuias(null, null, null) : emissorGuias;
    }

    /**
     * @param modo       {@code SIMULADO} ou {@code HTTP}
     * @param url        endereço do serviço (modo HTTP)
     * @param tempoLimite tempo máximo de espera pela resposta
     */
    public record EmissorGuias(Modo modo, String url, Duration tempoLimite) {
        public EmissorGuias {
            modo = modo == null ? Modo.SIMULADO : modo;
            tempoLimite = tempoLimite == null ? Duration.ofSeconds(30) : tempoLimite;
        }
    }

    public enum Modo {
        SIMULADO,
        HTTP
    }
}

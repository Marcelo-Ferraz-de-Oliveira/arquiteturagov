package br.gov.arquiteturagov.modulos.iptu;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.reactive.function.client.WebClient;

import br.gov.arquiteturagov.modulos.iptu.integracao.EmissorGuiasGateway;
import br.gov.arquiteturagov.modulos.iptu.integracao.EmissorGuiasHttp;
import br.gov.arquiteturagov.plataforma.fila.FalhaDefinitivaException;
import br.gov.arquiteturagov.plataforma.fila.ResultadoIncertoException;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;
import okhttp3.mockwebserver.SocketPolicy;

/** Tradução de respostas e falhas do serviço remoto pelo adaptador HTTP. */
class EmissorGuiasHttpTest {

    private MockWebServer servidor;
    private EmissorGuiasHttp emissor;
    private final EmissorGuiasGateway.SolicitacaoGuia solicitacao = new EmissorGuiasGateway.SolicitacaoGuia(
            "IPTU-42", "12345678901", "Fulano", new BigDecimal("2000.00"), LocalDate.of(2026, 3, 31), "IPTU 2026");

    @BeforeEach
    void iniciar() throws IOException {
        servidor = new MockWebServer();
        servidor.start();
        emissor = new EmissorGuiasHttp(WebClient.builder(), servidor.url("/").toString(), Duration.ofSeconds(1));
    }

    @AfterEach
    void parar() throws IOException {
        servidor.shutdown();
    }

    @Test
    void sucessoEnviaChaveDeIdempotencia() throws Exception {
        servidor.enqueue(new MockResponse().setHeader("Content-Type", "application/json")
                .setBody("{\"identificadorExterno\":\"B1\",\"codigoBarras\":\"816\",\"linhaDigitavel\":\"816 0\"}"));

        assertThat(emissor.emitir(solicitacao).codigoBarras()).isEqualTo("816");
        RecordedRequest requisicao = servidor.takeRequest();
        assertThat(requisicao.getPath()).isEqualTo("/guias");
        assertThat(requisicao.getHeader("Idempotency-Key")).isEqualTo("IPTU-42");
    }

    @Test
    void recusaDoServicoEFalhaDefinitiva() {
        servidor.enqueue(new MockResponse().setResponseCode(422));
        assertThatThrownBy(() -> emissor.emitir(solicitacao)).isInstanceOf(FalhaDefinitivaException.class);
    }

    @Test
    void erroDoServidorPodeSerRepetido() {
        servidor.enqueue(new MockResponse().setResponseCode(503));
        assertThatThrownBy(() -> emissor.emitir(solicitacao)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void semRespostaAposEnvioEIncerto() {
        servidor.enqueue(new MockResponse().setSocketPolicy(SocketPolicy.NO_RESPONSE));
        assertThatThrownBy(() -> emissor.emitir(solicitacao)).isInstanceOf(ResultadoIncertoException.class);
    }

    @Test
    void servidorForaDoArPodeSerRepetido() throws IOException {
        String url = servidor.url("/").toString();
        servidor.shutdown();
        EmissorGuiasHttp semServidor = new EmissorGuiasHttp(WebClient.builder(), url, Duration.ofSeconds(1));
        assertThatThrownBy(() -> semServidor.emitir(solicitacao)).isInstanceOf(IllegalStateException.class);
    }
}

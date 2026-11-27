package br.gov.arquiteturagov.modulos.iptu.integracao;

import java.net.ConnectException;
import java.time.Duration;

import org.springframework.http.MediaType;
import org.springframework.http.client.reactive.ReactorClientHttpConnector;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientRequestException;
import org.springframework.web.reactive.function.client.WebClientResponseException;

import br.gov.arquiteturagov.plataforma.fila.FalhaDefinitivaException;
import br.gov.arquiteturagov.plataforma.fila.ResultadoIncertoException;
import io.netty.channel.ChannelOption;
import io.netty.channel.ConnectTimeoutException;
import lombok.extern.slf4j.Slf4j;
import reactor.netty.http.client.HttpClient;

/**
 * Adaptador HTTP do {@link EmissorGuiasGateway}.
 *
 * <p>Concentra protocolo, tempo limite e tradução de erros:
 * <ul>
 * <li>HTTP 4xx: {@link FalhaDefinitivaException};</li>
 * <li>HTTP 5xx ou falha ao conectar (a requisição não chegou): exceção comum, nova tentativa;</li>
 * <li>tempo esgotado ou conexão interrompida depois do envio: {@link ResultadoIncertoException}.</li>
 * </ul>
 * O corpo das mensagens não é registrado em log, pois contém dados pessoais.
 */
@Slf4j
public class EmissorGuiasHttp implements EmissorGuiasGateway {

    private final WebClient cliente;

    public EmissorGuiasHttp(WebClient.Builder construtor, String urlBase, Duration tempoLimite) {
        HttpClient http = HttpClient.create()
                .option(ChannelOption.CONNECT_TIMEOUT_MILLIS, (int) Math.min(tempoLimite.toMillis(), 10_000))
                .responseTimeout(tempoLimite);
        this.cliente = construtor.clone()
                .baseUrl(urlBase)
                .clientConnector(new ReactorClientHttpConnector(http))
                .build();
    }

    @Override
    public GuiaRegistrada emitir(SolicitacaoGuia solicitacao) throws FalhaDefinitivaException, ResultadoIncertoException {
        try {
            GuiaRegistrada registrada = cliente.post()
                    .uri("/guias")
                    .contentType(MediaType.APPLICATION_JSON)
                    .header("Idempotency-Key", solicitacao.nossoNumero())
                    .bodyValue(solicitacao)
                    .retrieve()
                    .bodyToMono(GuiaRegistrada.class)
                    .block();
            if (registrada == null || registrada.codigoBarras() == null) {
                throw new ResultadoIncertoException("Resposta de sucesso sem código de barras", null);
            }
            return registrada;
        } catch (WebClientResponseException e) {
            if (e.getStatusCode().is4xxClientError()) {
                throw new FalhaDefinitivaException("Emissor recusou a guia: HTTP " + e.getStatusCode().value());
            }
            throw new IllegalStateException("Emissor indisponível: HTTP " + e.getStatusCode().value());
        } catch (WebClientRequestException e) {
            if (naoChegouAoServidor(e)) {
                throw new IllegalStateException("Falha ao conectar ao emissor: " + e.getMostSpecificCause().getMessage());
            }
            throw new ResultadoIncertoException("Sem resposta do emissor após o envio", e);
        }
    }

    private static boolean naoChegouAoServidor(WebClientRequestException e) {
        Throwable causa = e.getMostSpecificCause();
        return causa instanceof ConnectException || causa instanceof ConnectTimeoutException;
    }
}

package br.gov.arquiteturagov.modulos.iptu.integracao;

import java.math.BigDecimal;
import java.time.LocalDate;

import br.gov.arquiteturagov.plataforma.fila.FalhaDefinitivaException;
import br.gov.arquiteturagov.plataforma.fila.ResultadoIncertoException;

/**
 * Porta para o serviço que registra guias de pagamento no banco arrecadador.
 *
 * <p>O domínio depende só desta interface. As implementações ({@link EmissorGuiasHttp} e
 * {@link EmissorGuiasSimulado}) são escolhidas por configuração em {@code IptuIntegracaoConfig}.
 */
public interface EmissorGuiasGateway {

    /**
     * Registra a guia. O {@code nossoNumero} identifica a guia de forma única e é enviado como chave de
     * idempotência, para que uma repetição não registre outra cobrança.
     *
     * @throws FalhaDefinitivaException  o serviço recusou os dados; repetir não adianta
     * @throws ResultadoIncertoException a guia pode ter sido registrada sem confirmação
     * @throws RuntimeException          falha transitória; pode ser repetida
     */
    GuiaRegistrada emitir(SolicitacaoGuia solicitacao) throws FalhaDefinitivaException, ResultadoIncertoException;

    record SolicitacaoGuia(String nossoNumero, String cpfPagador, String nomePagador, BigDecimal valor,
            LocalDate vencimento, String descricao) {
    }

    record GuiaRegistrada(String identificadorExterno, String codigoBarras, String linhaDigitavel) {
    }
}

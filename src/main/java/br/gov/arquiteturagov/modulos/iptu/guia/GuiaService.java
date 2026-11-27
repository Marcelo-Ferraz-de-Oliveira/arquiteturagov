package br.gov.arquiteturagov.modulos.iptu.guia;

import java.time.Instant;
import java.util.Map;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.gov.arquiteturagov.modulos.iptu.configuracao.IptuBanco;
import br.gov.arquiteturagov.modulos.iptu.lancamento.Lancamento;
import br.gov.arquiteturagov.modulos.iptu.lancamento.LancamentoService;
import br.gov.arquiteturagov.plataforma.auditoria.RegistroAcoes;
import br.gov.arquiteturagov.plataforma.erro.RecursoNaoEncontradoException;
import br.gov.arquiteturagov.plataforma.erro.RegraNegocioException;
import br.gov.arquiteturagov.plataforma.fila.FilaPersistente;

/**
 * Solicitação de guias. A emissão em si é assíncrona: a guia e a tarefa de emissão são gravadas na
 * mesma transação, e o {@link ProcessadorEmissaoGuia} chama o banco arrecadador depois.
 */
@Service
public class GuiaService {

    private final GuiaPagamentoRepository guias;
    private final LancamentoService lancamentos;
    private final FilaPersistente fila;
    private final RegistroAcoes acoes;

    public GuiaService(GuiaPagamentoRepository guias, LancamentoService lancamentos,
            @Qualifier("iptuFila") FilaPersistente fila, @Qualifier("iptuRegistroAcoes") RegistroAcoes acoes) {
        this.guias = guias;
        this.lancamentos = lancamentos;
        this.fila = fila;
        this.acoes = acoes;
    }

    /**
     * Solicita a guia do lançamento. Se já houver guia emitida, em emissão ou incerta, devolve a existente
     * em vez de criar outra cobrança.
     */
    @Transactional(IptuBanco.TRANSACOES)
    public GuiaResposta solicitar(Long lancamentoId) {
        Lancamento lancamento = lancamentos.obterVisivel(lancamentoId);
        if (lancamento.isIsento()) {
            throw new RegraNegocioException("Lançamento isento não gera guia");
        }
        var existente = guias.findByLancamentoIdOrderBySolicitadaEmDesc(lancamentoId).stream()
                .filter(g -> g.getSituacao().bloqueiaNovaSolicitacao())
                .findFirst();
        if (existente.isPresent()) {
            return GuiaResposta.de(existente.get());
        }
        GuiaPagamento guia = guias.saveAndFlush(new GuiaPagamento(lancamento));
        fila.enfileirar(ProcessadorEmissaoGuia.TIPO, "emissao-guia-" + guia.getId(), Map.of("guiaId", guia.getId()));
        acoes.registrar("SOLICITACAO_GUIA", "guia_pagamento", guia.getId(),
                "Guia solicitada para o lançamento " + lancamentoId, null);
        return GuiaResposta.de(guia);
    }

    @Transactional(value = IptuBanco.TRANSACOES, readOnly = true)
    public GuiaResposta obter(Long id) {
        GuiaPagamento guia = guias.findById(id).orElseThrow(() -> new RecursoNaoEncontradoException("Guia", id));
        lancamentos.obterVisivel(guia.getLancamento().getId());
        return GuiaResposta.de(guia);
    }

    public record GuiaResposta(Long id, Long lancamentoId, GuiaPagamento.Situacao situacao, String codigoBarras,
            String linhaDigitavel, String erro, Instant solicitadaEm, Instant emitidaEm) {

        static GuiaResposta de(GuiaPagamento g) {
            return new GuiaResposta(g.getId(), g.getLancamento().getId(), g.getSituacao(), g.getCodigoBarras(),
                    g.getLinhaDigitavel(), g.getErro(), g.getSolicitadaEm(), g.getEmitidaEm());
        }
    }
}

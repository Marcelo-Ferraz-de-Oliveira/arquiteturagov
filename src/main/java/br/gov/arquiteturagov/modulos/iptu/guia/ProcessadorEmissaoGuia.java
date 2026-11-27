package br.gov.arquiteturagov.modulos.iptu.guia;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import br.gov.arquiteturagov.modulos.iptu.configuracao.IptuBanco;
import br.gov.arquiteturagov.modulos.iptu.integracao.EmissorGuiasGateway;
import br.gov.arquiteturagov.modulos.iptu.lancamento.Lancamento;
import br.gov.arquiteturagov.plataforma.auditoria.RegistroAcoes;
import br.gov.arquiteturagov.plataforma.fila.FalhaDefinitivaException;
import br.gov.arquiteturagov.plataforma.fila.ProcessadorTarefa;
import br.gov.arquiteturagov.plataforma.fila.ResultadoIncertoException;
import br.gov.arquiteturagov.plataforma.fila.TarefaReservada;
import tools.jackson.databind.json.JsonMapper;

/**
 * Registra a guia no banco arrecadador. A chamada remota acontece fora de transação; o resultado é
 * gravado na transação que conclui a tarefa.
 */
@Component
@Qualifier(IptuBanco.MODULO)
public class ProcessadorEmissaoGuia implements ProcessadorTarefa<EmissorGuiasGateway.GuiaRegistrada> {

    public static final String TIPO = "IPTU_EMISSAO_GUIA";

    private final GuiaPagamentoRepository guias;
    private final EmissorGuiasGateway emissor;
    private final TransactionTemplate transacao;
    private final RegistroAcoes acoes;
    private final JsonMapper json;

    public ProcessadorEmissaoGuia(GuiaPagamentoRepository guias, EmissorGuiasGateway emissor,
            @Qualifier(IptuBanco.TEMPLATE_TRANSACAO) TransactionTemplate transacao,
            @Qualifier("iptuRegistroAcoes") RegistroAcoes acoes, JsonMapper json) {
        this.guias = guias;
        this.emissor = emissor;
        this.transacao = transacao;
        this.acoes = acoes;
        this.json = json;
    }

    @Override
    public String tipo() {
        return TIPO;
    }

    @Override
    public EmissorGuiasGateway.GuiaRegistrada executar(TarefaReservada tarefa)
            throws FalhaDefinitivaException, ResultadoIncertoException {
        EmissorGuiasGateway.SolicitacaoGuia solicitacao = transacao.execute(status -> {
            GuiaPagamento guia = buscar(tarefa);
            Lancamento l = guia.getLancamento();
            return new EmissorGuiasGateway.SolicitacaoGuia(guia.nossoNumero(), l.getImovel().getCpfProprietario(),
                    l.getImovel().getNomeProprietario(), l.getValor(), l.getVencimento(),
                    "IPTU " + l.getExercicio() + " - inscrição " + l.getImovel().getInscricao());
        });
        return emissor.emitir(solicitacao);
    }

    @Override
    public void registrarSucesso(TarefaReservada tarefa, EmissorGuiasGateway.GuiaRegistrada resultado) {
        GuiaPagamento guia = buscar(tarefa);
        guia.registrarEmissao(resultado.identificadorExterno(), resultado.codigoBarras(), resultado.linhaDigitavel());
        acoes.registrar("EMISSAO_GUIA", "guia_pagamento", guia.getId(), "Guia registrada no banco arrecadador", null);
    }

    @Override
    public void registrarFalhaDefinitiva(TarefaReservada tarefa, String erro) {
        GuiaPagamento guia = buscar(tarefa);
        guia.registrarErro(erro);
        acoes.registrar("ERRO_EMISSAO_GUIA", "guia_pagamento", guia.getId(), "Falha na emissão: " + erro, null);
    }

    @Override
    public void registrarIncerteza(TarefaReservada tarefa, String erro) {
        GuiaPagamento guia = buscar(tarefa);
        guia.registrarIncerteza(erro);
        acoes.registrar("EMISSAO_GUIA_INCERTA", "guia_pagamento", guia.getId(),
                "Emissão sem confirmação; verificar no banco arrecadador antes de nova emissão", null);
    }

    private GuiaPagamento buscar(TarefaReservada tarefa) {
        Long guiaId = json.readTree(tarefa.payload()).get("guiaId").asLong();
        return guias.buscarCompleta(guiaId).orElseThrow();
    }
}

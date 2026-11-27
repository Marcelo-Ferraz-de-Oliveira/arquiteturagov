package br.gov.arquiteturagov.modulos.iptu.isencao;

import java.time.Instant;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public final class PedidoIsencaoDtos {

    private PedidoIsencaoDtos() {
    }

    public record Abertura(
            @NotNull Long lancamentoId,
            @NotNull PedidoIsencao.MotivoIsencao motivo,
            @NotBlank @Size(max = 2000) String justificativa,
            @NotBlank String documentoChave) {
    }

    public record Decisao(@Size(max = 2000) String fundamento) {
    }

    public record Resposta(Long id, Long lancamentoId, String inscricao, Integer exercicio,
            PedidoIsencao.MotivoIsencao motivo, String justificativa, SituacaoPedidoIsencao situacao,
            String fundamentoDecisao, Instant abertoEm, Instant decididoEm) {

        public static Resposta de(PedidoIsencao p) {
            return new Resposta(p.getId(), p.getLancamento().getId(), p.getLancamento().getImovel().getInscricao(),
                    p.getLancamento().getExercicio(), p.getMotivo(), p.getJustificativa(), p.getSituacao(),
                    p.getFundamentoDecisao(), p.getAbertoEm(), p.getDecididoEm());
        }
    }

    /** Uma versão do pedido no histórico do Envers. */
    public record Versao(Long revisao, Instant momento, String autor, String operacao,
            SituacaoPedidoIsencao situacao, String fundamentoDecisao) {
    }
}

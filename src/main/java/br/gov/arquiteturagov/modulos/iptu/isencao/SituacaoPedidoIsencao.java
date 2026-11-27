package br.gov.arquiteturagov.modulos.iptu.isencao;

import java.util.Map;
import java.util.Set;

import br.gov.arquiteturagov.plataforma.erro.RegraNegocioException;

/**
 * Máquina de estados do pedido de isenção.
 *
 * <pre>
 * EM_ANALISE ──► DEFERIDO
 *     │  └─────► INDEFERIDO
 *     └────────► CANCELADO (pelo requerente)
 * </pre>
 */
public enum SituacaoPedidoIsencao {
    EM_ANALISE,
    DEFERIDO,
    INDEFERIDO,
    CANCELADO;

    private static final Map<SituacaoPedidoIsencao, Set<SituacaoPedidoIsencao>> TRANSICOES = Map.of(
            EM_ANALISE, Set.of(DEFERIDO, INDEFERIDO, CANCELADO),
            DEFERIDO, Set.of(),
            INDEFERIDO, Set.of(),
            CANCELADO, Set.of());

    public boolean podeIrPara(SituacaoPedidoIsencao destino) {
        return TRANSICOES.get(this).contains(destino);
    }

    public void validarTransicao(SituacaoPedidoIsencao destino) {
        if (!podeIrPara(destino)) {
            throw new RegraNegocioException("Pedido em " + this + " não pode passar para " + destino);
        }
    }
}

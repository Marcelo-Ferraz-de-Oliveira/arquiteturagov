package br.gov.arquiteturagov.modulos.creche.inscricao;

import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

import br.gov.arquiteturagov.plataforma.erro.RegraNegocioException;

/**
 * Máquina de estados da inscrição em creche.
 *
 * <pre>
 * AGUARDANDO_ANALISE ──► NA_FILA ──► CONVOCADA ──► MATRICULADA
 *        │                  │            │
 *        ├──► INDEFERIDA    └────────────┴──► DESISTENTE
 *        └──► DESISTENTE
 * </pre>
 */
public enum SituacaoInscricao {
    AGUARDANDO_ANALISE,
    NA_FILA,
    INDEFERIDA,
    CONVOCADA,
    MATRICULADA,
    DESISTENTE;

    /** Situações em que a criança ainda ocupa a fila ou uma vaga; impedem outra inscrição. */
    public static final Set<SituacaoInscricao> ATIVAS = EnumSet.of(AGUARDANDO_ANALISE, NA_FILA, CONVOCADA, MATRICULADA);

    private static final Map<SituacaoInscricao, Set<SituacaoInscricao>> TRANSICOES = Map.of(
            AGUARDANDO_ANALISE, EnumSet.of(NA_FILA, INDEFERIDA, DESISTENTE),
            NA_FILA, EnumSet.of(CONVOCADA, DESISTENTE),
            CONVOCADA, EnumSet.of(MATRICULADA, DESISTENTE),
            INDEFERIDA, EnumSet.noneOf(SituacaoInscricao.class),
            MATRICULADA, EnumSet.noneOf(SituacaoInscricao.class),
            DESISTENTE, EnumSet.noneOf(SituacaoInscricao.class));

    public boolean podeIrPara(SituacaoInscricao destino) {
        return TRANSICOES.get(this).contains(destino);
    }

    public void validarTransicao(SituacaoInscricao destino) {
        if (!podeIrPara(destino)) {
            throw new RegraNegocioException("Inscrição em " + this + " não pode passar para " + destino);
        }
    }
}

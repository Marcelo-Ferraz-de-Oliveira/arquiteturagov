package br.gov.arquiteturagov.plataforma.fila;

import java.time.Duration;

/**
 * Parâmetros da fila de um módulo, lidos de {@code app.<modulo>.fila}.
 *
 * @param lote             tarefas reservadas por ciclo do despachante
 * @param prazoReserva     tempo que uma instância tem para concluir a tarefa antes que outra assuma
 * @param esperaBase       espera antes da nova tentativa, multiplicada pelo número da tentativa
 * @param maximoTentativas tentativas antes de encerrar com erro
 * @param threads          threads do pool de processamento
 */
public record ConfiguracaoFila(Integer lote, Duration prazoReserva, Duration esperaBase, Integer maximoTentativas,
        Integer threads) {

    public ConfiguracaoFila {
        lote = lote == null ? 10 : lote;
        prazoReserva = prazoReserva == null ? Duration.ofMinutes(5) : prazoReserva;
        esperaBase = esperaBase == null ? Duration.ofMinutes(1) : esperaBase;
        maximoTentativas = maximoTentativas == null ? 5 : maximoTentativas;
        threads = threads == null ? 2 : threads;
    }

    public static ConfiguracaoFila padrao() {
        return new ConfiguracaoFila(null, null, null, null, null);
    }
}

package br.gov.arquiteturagov.modulos.creche.classificacao;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Critérios de classificação da fila de espera, sem dependência de banco ou de Spring.
 *
 * <p>Pontuação:
 * <ul>
 * <li>renda per capita até 50% da referência: 30 pontos; até 100%: 20; até 200%: 10; acima: 0;</li>
 * <li>irmão matriculado na mesma unidade: 15 pontos.</li>
 * </ul>
 * Ordem: maior pontuação; em empate, inscrição mais antiga; persistindo, menor identificador.
 */
public final class ClassificadorFilaEspera {

    static final int PONTOS_IRMAO = 15;

    private final BigDecimal rendaPerCapitaReferencia;

    public ClassificadorFilaEspera(BigDecimal rendaPerCapitaReferencia) {
        if (rendaPerCapitaReferencia == null || rendaPerCapitaReferencia.signum() <= 0) {
            throw new IllegalArgumentException("Renda de referência deve ser positiva");
        }
        this.rendaPerCapitaReferencia = rendaPerCapitaReferencia;
    }

    public int pontuar(Candidata c) {
        BigDecimal perCapita = c.rendaFamiliar().divide(BigDecimal.valueOf(Math.max(1, c.pessoasFamilia())), 2,
                RoundingMode.HALF_EVEN);
        BigDecimal proporcao = perCapita.divide(rendaPerCapitaReferencia, 4, RoundingMode.HALF_EVEN);
        int pontos;
        if (proporcao.compareTo(new BigDecimal("0.5")) <= 0) {
            pontos = 30;
        } else if (proporcao.compareTo(BigDecimal.ONE) <= 0) {
            pontos = 20;
        } else if (proporcao.compareTo(BigDecimal.TWO) <= 0) {
            pontos = 10;
        } else {
            pontos = 0;
        }
        return pontos + (c.irmaoNaUnidade() ? PONTOS_IRMAO : 0);
    }

    /** Classifica as candidatas de uma unidade, atribuindo posições a partir de 1. */
    public List<Classificacao> classificar(List<Candidata> candidatas) {
        record Pontuada(Candidata candidata, int pontos) {
        }
        List<Pontuada> ordenadas = candidatas.stream()
                .map(c -> new Pontuada(c, pontuar(c)))
                .sorted(Comparator.comparingInt(Pontuada::pontos).reversed()
                        .thenComparing(p -> p.candidata().inscritaEm())
                        .thenComparing(p -> p.candidata().id()))
                .toList();
        List<Classificacao> resultado = new ArrayList<>(ordenadas.size());
        for (int i = 0; i < ordenadas.size(); i++) {
            resultado.add(new Classificacao(ordenadas.get(i).candidata().id(), ordenadas.get(i).pontos(), i + 1));
        }
        return resultado;
    }

    public record Candidata(Long id, BigDecimal rendaFamiliar, int pessoasFamilia, boolean irmaoNaUnidade,
            Instant inscritaEm) {
    }

    public record Classificacao(Long id, int pontuacao, int posicao) {
    }
}

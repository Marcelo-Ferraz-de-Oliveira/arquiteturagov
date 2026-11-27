package br.gov.arquiteturagov.modulos.iptu.lancamento;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * Cálculo do IPTU, sem dependência de banco ou de Spring, para ser testado isoladamente.
 *
 * <p>A alíquota é a da faixa em que o valor venal se enquadra (a primeira cujo limite é maior ou igual ao
 * valor; a faixa sem limite vale para o restante). O imposto é {@code valor venal × alíquota},
 * arredondado em centavos.
 */
public final class CalculadoraIptu {

    private CalculadoraIptu() {
    }

    public static Calculo calcular(BigDecimal valorVenal, List<Faixa> faixas) {
        Objects.requireNonNull(valorVenal, "valorVenal");
        if (valorVenal.signum() <= 0) {
            throw new IllegalArgumentException("Valor venal deve ser positivo");
        }
        Faixa faixa = faixas.stream()
                .sorted(Comparator.comparing(Faixa::ate, Comparator.nullsLast(Comparator.naturalOrder())))
                .filter(f -> f.ate() == null || valorVenal.compareTo(f.ate()) <= 0)
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Nenhuma faixa de alíquota abrange o valor " + valorVenal));
        BigDecimal valor = valorVenal.multiply(faixa.aliquota()).setScale(2, RoundingMode.HALF_EVEN);
        return new Calculo(faixa.aliquota(), valor);
    }

    /** @param ate limite superior da faixa, ou {@code null} para a última */
    public record Faixa(BigDecimal ate, BigDecimal aliquota) {
    }

    public record Calculo(BigDecimal aliquota, BigDecimal valor) {
    }
}

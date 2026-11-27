package br.gov.arquiteturagov.modulos.iptu;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.api.Test;

import br.gov.arquiteturagov.modulos.iptu.isencao.SituacaoPedidoIsencao;
import br.gov.arquiteturagov.modulos.iptu.lancamento.CalculadoraIptu;
import br.gov.arquiteturagov.plataforma.erro.RegraNegocioException;

/** Regras puras do IPTU, sem Spring e sem banco. */
class RegrasIptuTest {

    private static final List<CalculadoraIptu.Faixa> FAIXAS = List.of(
            new CalculadoraIptu.Faixa(null, new BigDecimal("0.012")),
            new CalculadoraIptu.Faixa(new BigDecimal("150000.00"), new BigDecimal("0.008")),
            new CalculadoraIptu.Faixa(new BigDecimal("500000.00"), new BigDecimal("0.010")));

    @ParameterizedTest
    @CsvSource({
            "100000.00, 0.008, 800.00",
            "150000.00, 0.008, 1200.00",
            "150000.01, 0.010, 1500.00",
            "500000.00, 0.010, 5000.00",
            "800000.00, 0.012, 9600.00",
            "123456.78, 0.008, 987.65"
    })
    void aplicaAAliquotaDaFaixaDoValorVenal(String venal, String aliquota, String imposto) {
        CalculadoraIptu.Calculo calculo = CalculadoraIptu.calcular(new BigDecimal(venal), FAIXAS);
        assertThat(calculo.aliquota()).isEqualByComparingTo(aliquota);
        assertThat(calculo.valor()).isEqualByComparingTo(imposto);
    }

    @Test
    void recusaValorVenalNaoPositivoOuSemFaixa() {
        assertThatThrownBy(() -> CalculadoraIptu.calcular(BigDecimal.ZERO, FAIXAS))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> CalculadoraIptu.calcular(BigDecimal.TEN, List.of()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void decisoesDoPedidoDeIsencaoSaoDefinitivas() {
        assertThat(SituacaoPedidoIsencao.EM_ANALISE.podeIrPara(SituacaoPedidoIsencao.DEFERIDO)).isTrue();
        assertThat(SituacaoPedidoIsencao.EM_ANALISE.podeIrPara(SituacaoPedidoIsencao.CANCELADO)).isTrue();
        for (SituacaoPedidoIsencao finalizada : List.of(SituacaoPedidoIsencao.DEFERIDO,
                SituacaoPedidoIsencao.INDEFERIDO, SituacaoPedidoIsencao.CANCELADO)) {
            for (SituacaoPedidoIsencao destino : SituacaoPedidoIsencao.values()) {
                assertThat(finalizada.podeIrPara(destino)).isFalse();
            }
        }
        assertThatThrownBy(() -> SituacaoPedidoIsencao.DEFERIDO.validarTransicao(SituacaoPedidoIsencao.INDEFERIDO))
                .isInstanceOf(RegraNegocioException.class);
    }
}

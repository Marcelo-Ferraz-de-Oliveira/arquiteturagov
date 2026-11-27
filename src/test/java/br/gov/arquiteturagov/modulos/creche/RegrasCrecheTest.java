package br.gov.arquiteturagov.modulos.creche;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Test;

import br.gov.arquiteturagov.modulos.creche.classificacao.ClassificadorFilaEspera;
import br.gov.arquiteturagov.modulos.creche.classificacao.ClassificadorFilaEspera.Candidata;
import br.gov.arquiteturagov.modulos.creche.inscricao.SituacaoInscricao;

/** Regras puras do módulo Creche, sem Spring e sem banco. */
class RegrasCrecheTest {

    private final ClassificadorFilaEspera classificador = new ClassificadorFilaEspera(new BigDecimal("1000.00"));
    private final Instant t0 = Instant.parse("2026-01-10T10:00:00Z");

    @Test
    void pontuaPorFaixaDeRendaPerCapitaEIrmao() {
        assertThat(classificador.pontuar(candidata(1, "2000", 4, false, t0))).isEqualTo(30); // 500 = 50%
        assertThat(classificador.pontuar(candidata(2, "3000", 3, false, t0))).isEqualTo(20); // 1000 = 100%
        assertThat(classificador.pontuar(candidata(3, "4000", 2, false, t0))).isEqualTo(10); // 2000 = 200%
        assertThat(classificador.pontuar(candidata(4, "9000", 3, false, t0))).isZero();      // 3000 = 300%
        assertThat(classificador.pontuar(candidata(5, "9000", 3, true, t0))).isEqualTo(15);
    }

    @Test
    void ordenaPorPontuacaoDepoisPorDataDeInscricao() {
        List<ClassificadorFilaEspera.Classificacao> resultado = classificador.classificar(List.of(
                candidata(10, "9000", 3, false, t0),
                candidata(11, "2000", 4, false, t0.plusSeconds(60)),
                candidata(12, "2000", 4, false, t0)));

        assertThat(resultado).extracting(ClassificadorFilaEspera.Classificacao::id).containsExactly(12L, 11L, 10L);
        assertThat(resultado).extracting(ClassificadorFilaEspera.Classificacao::posicao).containsExactly(1, 2, 3);
    }

    @Test
    void transicoesDaInscricao() {
        assertThat(SituacaoInscricao.AGUARDANDO_ANALISE.podeIrPara(SituacaoInscricao.NA_FILA)).isTrue();
        assertThat(SituacaoInscricao.NA_FILA.podeIrPara(SituacaoInscricao.CONVOCADA)).isTrue();
        assertThat(SituacaoInscricao.CONVOCADA.podeIrPara(SituacaoInscricao.MATRICULADA)).isTrue();
        assertThat(SituacaoInscricao.AGUARDANDO_ANALISE.podeIrPara(SituacaoInscricao.MATRICULADA)).isFalse();
        assertThat(SituacaoInscricao.NA_FILA.podeIrPara(SituacaoInscricao.MATRICULADA)).isFalse();
        assertThat(SituacaoInscricao.MATRICULADA.podeIrPara(SituacaoInscricao.DESISTENTE)).isFalse();
    }

    private static Candidata candidata(long id, String renda, int pessoas, boolean irmao, Instant inscrita) {
        return new Candidata(id, new BigDecimal(renda), pessoas, irmao, inscrita);
    }
}

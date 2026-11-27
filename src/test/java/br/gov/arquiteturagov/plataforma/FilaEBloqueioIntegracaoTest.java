package br.gov.arquiteturagov.plataforma;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

import br.gov.arquiteturagov.TesteIntegracaoBase;
import br.gov.arquiteturagov.modulos.creche.configuracao.CrecheBanco;
import br.gov.arquiteturagov.plataforma.agendamento.BloqueioAgendamento;
import br.gov.arquiteturagov.plataforma.fila.FilaPersistente;
import br.gov.arquiteturagov.plataforma.fila.TarefaReservada;
import tools.jackson.databind.json.JsonMapper;

/** Fila persistente e bloqueio de agendamento contra PostgreSQL real (banco do módulo Creche). */
class FilaEBloqueioIntegracaoTest extends TesteIntegracaoBase {

    private static final String TIPO_TESTE = "TESTE_FILA";

    @Autowired
    @Qualifier(CrecheBanco.JDBC)
    JdbcTemplate jdbc;

    @Autowired
    @Qualifier(CrecheBanco.TEMPLATE_TRANSACAO)
    TransactionTemplate transacao;

    @Autowired
    JsonMapper jsonMapper;

    @Test
    void mesmaChaveDeIdempotenciaNaoCriaOutraTarefa() {
        FilaPersistente fila = new FilaPersistente(jdbc, jsonMapper, 3);
        String chave = "idem-" + UUID.randomUUID();
        UUID primeira = transacao.execute(s -> fila.enfileirar(TIPO_TESTE, chave, Map.of("n", 1)));
        UUID segunda = transacao.execute(s -> fila.enfileirar(TIPO_TESTE, chave, Map.of("n", 2)));
        assertThat(segunda).isEqualTo(primeira);
    }

    @Test
    void reservasSimultaneasNaoPegamAMesmaTarefa() {
        FilaPersistente fila = new FilaPersistente(jdbc, jsonMapper, 3);
        limparTarefasDeTeste();
        for (int i = 0; i < 6; i++) {
            int n = i;
            transacao.executeWithoutResult(s -> fila.enfileirar(TIPO_TESTE, "conc-" + UUID.randomUUID(), Map.of("n", n)));
        }
        // Duas "réplicas" reservam dentro de transações abertas ao mesmo tempo.
        List<TarefaReservada> primeira = transacao.execute(s -> {
            List<TarefaReservada> r1 = fila.reservar(4, Duration.ofMinutes(1));
            List<TarefaReservada> r2 = new TransactionTemplate(transacao.getTransactionManager()) {
                {
                    setPropagationBehavior(PROPAGATION_REQUIRES_NEW);
                }
            }.execute(s2 -> fila.reservar(4, Duration.ofMinutes(1)));
            assertThat(r2).extracting(TarefaReservada::id)
                    .doesNotContainAnyElementsOf(r1.stream().map(TarefaReservada::id).toList());
            return r1;
        });
        assertThat(primeira).hasSize(4);
    }

    @Test
    void reservaExpiradaNaoConcluiEFalhasEsgotamTentativas() {
        FilaPersistente fila = new FilaPersistente(jdbc, jsonMapper, 2);
        limparTarefasDeTeste();
        UUID id = transacao.execute(s -> fila.enfileirar(TIPO_TESTE, "exp-" + UUID.randomUUID(), Map.of()));

        TarefaReservada expirada = transacao.execute(s -> fila.reservar(1, Duration.ofMillis(-1))).getFirst();
        Boolean concluiu = transacao.execute(s -> fila.concluir(expirada));
        assertThat(concluiu).isFalse();

        // Outra instância assume a tarefa expirada (2ª tentativa) e falha: tentativas esgotadas.
        TarefaReservada retomada = transacao.execute(s -> fila.reservar(1, Duration.ofMinutes(1))).getFirst();
        assertThat(retomada.id()).isEqualTo(id);
        assertThat(retomada.tentativa()).isEqualTo(2);
        Boolean encerrou = transacao.execute(s -> fila.registrarFalha(retomada, "falhou", Duration.ZERO));
        assertThat(encerrou).isTrue();
        assertThat(fila.situacao(id)).isEqualTo("ERRO");
    }

    @Test
    void bloqueioPermiteUmaExecucaoPorVez() {
        BloqueioAgendamento replica1 = new BloqueioAgendamento(jdbc);
        BloqueioAgendamento replica2 = new BloqueioAgendamento(jdbc);
        String rotina = "rotina-" + UUID.randomUUID();
        AtomicInteger execucoes = new AtomicInteger();

        boolean executouNa1 = replica1.executar(rotina, Duration.ofMinutes(5), Duration.ofMinutes(10), () -> {
            // Enquanto a réplica 1 executa, a réplica 2 não consegue o bloqueio.
            assertThat(replica2.executar(rotina, Duration.ZERO, Duration.ofMinutes(10), execucoes::incrementAndGet))
                    .isFalse();
            execucoes.incrementAndGet();
        });
        assertThat(executouNa1).isTrue();
        // A duração mínima segura a rotina mesmo após o término.
        assertThat(replica2.executar(rotina, Duration.ZERO, Duration.ofMinutes(10), execucoes::incrementAndGet)).isFalse();
        assertThat(execucoes).hasValue(1);

        jdbc.update("UPDATE bloqueio_agendamento SET bloqueado_ate = ? WHERE rotina = ?",
                java.sql.Timestamp.from(Instant.now().minusSeconds(1)), rotina);
        assertThat(replica2.executar(rotina, Duration.ZERO, Duration.ofMinutes(10), execucoes::incrementAndGet)).isTrue();
    }

    private void limparTarefasDeTeste() {
        jdbc.update("DELETE FROM tarefa WHERE tipo = ?", TIPO_TESTE);
    }
}

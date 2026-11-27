package br.gov.arquiteturagov.plataforma.agendamento;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;

import lombok.extern.slf4j.Slf4j;

/**
 * Garante que uma rotina agendada rode em uma única réplica, usando a tabela {@code bloqueio_agendamento}
 * do banco do módulo, sem componente extra de coordenação.
 *
 * <p>A réplica que consegue atualizar a linha da rotina (porque o bloqueio anterior venceu) executa; as
 * demais pulam. O bloqueio dura no mínimo {@code duracaoMinima}, para que outra réplica com relógio
 * levemente adiantado não repita a rotina logo depois, e no máximo {@code duracaoMaxima}, para que uma
 * réplica que caiu não bloqueie a rotina para sempre.
 */
@Slf4j
public class BloqueioAgendamento {

    private final JdbcTemplate jdbc;
    private final String instancia = UUID.randomUUID().toString();

    public BloqueioAgendamento(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** @return {@code true} se a rotina foi executada por esta réplica */
    public boolean executar(String rotina, Duration duracaoMinima, Duration duracaoMaxima, Runnable acao) {
        Instant inicio = Instant.now();
        if (!adquirir(rotina, inicio, duracaoMaxima)) {
            log.debug("Rotina {} em execução ou executada recentemente por outra réplica", rotina);
            return false;
        }
        try {
            acao.run();
            return true;
        } finally {
            Instant liberarEm = max(Instant.now(), inicio.plus(duracaoMinima));
            jdbc.update("UPDATE bloqueio_agendamento SET bloqueado_ate = ? WHERE rotina = ? AND dono = ?",
                    Timestamp.from(liberarEm), rotina, instancia);
        }
    }

    boolean adquirir(String rotina, Instant agora, Duration duracaoMaxima) {
        int linhas = jdbc.update("""
                INSERT INTO bloqueio_agendamento (rotina, bloqueado_ate, dono, adquirido_em)
                VALUES (?, ?, ?, ?)
                ON CONFLICT (rotina) DO UPDATE
                    SET bloqueado_ate = EXCLUDED.bloqueado_ate, dono = EXCLUDED.dono, adquirido_em = EXCLUDED.adquirido_em
                    WHERE bloqueio_agendamento.bloqueado_ate <= ?
                """, rotina, Timestamp.from(agora.plus(duracaoMaxima)), instancia, Timestamp.from(agora),
                Timestamp.from(agora));
        return linhas == 1;
    }

    private static Instant max(Instant a, Instant b) {
        return a.isAfter(b) ? a : b;
    }
}

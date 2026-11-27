package br.gov.arquiteturagov.plataforma.fila;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;

import tools.jackson.databind.json.JsonMapper;

/**
 * Fila de tarefas guardada na tabela {@code tarefa} do banco do módulo, sem broker de mensagens.
 *
 * <ul>
 * <li><b>Enfileirar</b> participa da transação da regra de negócio: a tarefa só existe se a regra for
 * gravada (padrão <i>transactional outbox</i>).</li>
 * <li><b>Idempotência</b>: a chave de idempotência é única; enfileirar duas vezes a mesma chave não cria
 * outra tarefa.</li>
 * <li><b>Reserva</b>: {@code FOR UPDATE SKIP LOCKED} permite que várias réplicas consumam a fila sem
 * pegar a mesma tarefa. A reserva tem prazo; se a instância cair, outra assume depois do prazo.</li>
 * <li><b>Conclusão condicionada</b>: só conclui quem tem o token de uma reserva ainda válida.</li>
 * </ul>
 */
public class FilaPersistente {

    private static final int MAXIMO_ERRO = 1000;

    private final JdbcTemplate jdbc;
    private final JsonMapper json;
    private final int maximoTentativas;

    public FilaPersistente(JdbcTemplate jdbc, JsonMapper json, int maximoTentativas) {
        this.jdbc = jdbc;
        this.json = json;
        this.maximoTentativas = maximoTentativas;
    }

    /**
     * Enfileira uma tarefa. Deve ser chamado dentro da transação da regra de negócio.
     *
     * @return id da tarefa criada, ou da já existente com a mesma chave
     */
    public UUID enfileirar(String tipo, String chaveIdempotencia, Object payload) {
        UUID id = UUID.randomUUID();
        Timestamp agora = Timestamp.from(Instant.now());
        int inseridas = jdbc.update("""
                INSERT INTO tarefa (id, tipo, chave_idempotencia, payload, situacao, tentativas, maximo_tentativas,
                                    proxima_execucao, criada_em)
                VALUES (?, ?, ?, ?, 'PENDENTE', 0, ?, ?, ?)
                ON CONFLICT (chave_idempotencia) DO NOTHING
                """, id, tipo, chaveIdempotencia, json.writeValueAsString(payload), maximoTentativas, agora, agora);
        if (inseridas == 1) {
            return id;
        }
        return jdbc.queryForObject("SELECT id FROM tarefa WHERE chave_idempotencia = ?", UUID.class,
                chaveIdempotencia);
    }

    /** Reserva até {@code limite} tarefas prontas, incluindo as de reservas expiradas. Requer transação. */
    public List<TarefaReservada> reservar(int limite, Duration prazo) {
        Instant agora = Instant.now();
        UUID token = UUID.randomUUID();
        return jdbc.query("""
                UPDATE tarefa SET situacao = 'EM_PROCESSAMENTO', token_execucao = ?, reservada_ate = ?,
                                  tentativas = tentativas + 1
                WHERE id IN (
                    SELECT id FROM tarefa
                    WHERE (situacao = 'PENDENTE' AND proxima_execucao <= ?)
                       OR (situacao = 'EM_PROCESSAMENTO' AND reservada_ate < ?)
                    ORDER BY criada_em
                    LIMIT ?
                    FOR UPDATE SKIP LOCKED)
                RETURNING id, tipo, payload, token_execucao, tentativas
                """,
                (rs, i) -> new TarefaReservada(rs.getObject("id", UUID.class), rs.getString("tipo"),
                        rs.getString("payload"), rs.getObject("token_execucao", UUID.class), rs.getInt("tentativas")),
                token, Timestamp.from(agora.plus(prazo)), Timestamp.from(agora), Timestamp.from(agora), limite);
    }

    /** Conclui a tarefa se a reserva ainda for válida. Deve rodar na transação que grava o resultado. */
    public boolean concluir(TarefaReservada tarefa) {
        return encerrar(tarefa, "CONCLUIDA", null);
    }

    /** Marca a tarefa como incerta se a reserva ainda for válida. */
    public boolean marcarIncerta(TarefaReservada tarefa, String erro) {
        return encerrar(tarefa, "INCERTA", erro);
    }

    /** Encerra a tarefa com erro, sem novas tentativas. */
    public boolean marcarErro(TarefaReservada tarefa, String erro) {
        return encerrar(tarefa, "ERRO", erro);
    }

    /**
     * Registra uma falha transitória: volta a tarefa para a fila com espera crescente ou, se as tentativas
     * se esgotaram, encerra com erro.
     *
     * @return {@code true} se a tarefa foi encerrada com erro definitivo
     */
    public boolean registrarFalha(TarefaReservada tarefa, String erro, Duration esperaBase) {
        if (tarefa.tentativa() >= maximoTentativas) {
            return marcarErro(tarefa, erro);
        }
        Instant proxima = Instant.now().plus(esperaBase.multipliedBy(tarefa.tentativa()));
        jdbc.update("""
                UPDATE tarefa SET situacao = 'PENDENTE', token_execucao = NULL, reservada_ate = NULL,
                                  proxima_execucao = ?, ultimo_erro = ?
                WHERE id = ? AND token_execucao = ?
                """, Timestamp.from(proxima), truncar(erro), tarefa.id(), tarefa.token());
        return false;
    }

    private boolean encerrar(TarefaReservada tarefa, String situacao, String erro) {
        Instant agora = Instant.now();
        return jdbc.update("""
                UPDATE tarefa SET situacao = ?, token_execucao = NULL, reservada_ate = NULL, encerrada_em = ?,
                                  ultimo_erro = ?
                WHERE id = ? AND token_execucao = ? AND reservada_ate > ?
                """, situacao, Timestamp.from(agora), truncar(erro), tarefa.id(), tarefa.token(),
                Timestamp.from(agora)) == 1;
    }

    public String situacao(UUID id) {
        return jdbc.queryForObject("SELECT situacao FROM tarefa WHERE id = ?", String.class, id);
    }

    private static String truncar(String texto) {
        if (texto == null) {
            return null;
        }
        return texto.length() <= MAXIMO_ERRO ? texto : texto.substring(0, MAXIMO_ERRO);
    }
}

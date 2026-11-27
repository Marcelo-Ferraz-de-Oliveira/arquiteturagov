package br.gov.arquiteturagov.plataforma.auditoria;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;

import org.springframework.jdbc.core.JdbcTemplate;

import br.gov.arquiteturagov.plataforma.seguranca.UsuarioAtual;
import tools.jackson.databind.json.JsonMapper;

/**
 * Trilha de ações de negócio, legível por cidadãos e gestores ("quem fez o quê, quando e a partir de
 * qual estado").
 *
 * <p>Complementa o Hibernate Envers: o Envers guarda cada versão técnica da entidade; esta trilha guarda
 * o significado da decisão. Grava na tabela {@code registro_acao} do banco do módulo, dentro da mesma
 * transação da regra de negócio. Uma instância é criada por módulo.
 */
public class RegistroAcoes {

    private final JdbcTemplate jdbc;
    private final JsonMapper json;

    public RegistroAcoes(JdbcTemplate jdbc, JsonMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    /**
     * @param tipo           tipo da ação, por exemplo {@code DEFERIMENTO_ISENCAO}
     * @param entidade       nome da entidade afetada
     * @param entidadeId     identificador da entidade
     * @param descricao      texto legível
     * @param estadoAnterior representação do estado antes da ação (serializada em JSON), ou {@code null}
     */
    public void registrar(String tipo, String entidade, Object entidadeId, String descricao, Object estadoAnterior) {
        jdbc.update("""
                INSERT INTO registro_acao (tipo, entidade, entidade_id, descricao, estado_anterior, autor, momento)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """,
                tipo, entidade, String.valueOf(entidadeId), descricao,
                estadoAnterior == null ? null : json.writeValueAsString(estadoAnterior),
                UsuarioAtual.identificacaoParaAuditoria(), Timestamp.from(Instant.now()));
    }

    public List<Acao> listar(String entidade, Object entidadeId) {
        return jdbc.query("""
                SELECT tipo, descricao, estado_anterior, autor, momento
                FROM registro_acao WHERE entidade = ? AND entidade_id = ? ORDER BY momento, id
                """,
                (rs, i) -> new Acao(rs.getString("tipo"), rs.getString("descricao"), rs.getString("estado_anterior"),
                        rs.getString("autor"), rs.getTimestamp("momento").toInstant()),
                entidade, String.valueOf(entidadeId));
    }

    public record Acao(String tipo, String descricao, String estadoAnterior, String autor, Instant momento) {
    }
}

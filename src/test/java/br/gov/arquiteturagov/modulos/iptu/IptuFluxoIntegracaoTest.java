package br.gov.arquiteturagov.modulos.iptu;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.MediaType;
import org.springframework.transaction.support.TransactionTemplate;

import br.gov.arquiteturagov.TesteIntegracaoBase;
import br.gov.arquiteturagov.modulos.iptu.configuracao.IptuBanco;
import br.gov.arquiteturagov.plataforma.fila.DespachanteFila;
import br.gov.arquiteturagov.plataforma.fila.FilaPersistente;
import br.gov.arquiteturagov.plataforma.fila.TarefaReservada;
import tools.jackson.databind.JsonNode;

/** Fluxos do módulo IPTU pela API, com banco real. */
class IptuFluxoIntegracaoTest extends TesteIntegracaoBase {

    private static final int EXERCICIO = 2026;

    @Autowired
    @Qualifier("iptuFila")
    FilaPersistente fila;

    @Autowired
    @Qualifier("iptuDespachante")
    DespachanteFila despachante;

    @Autowired
    @Qualifier(IptuBanco.TEMPLATE_TRANSACAO)
    TransactionTemplate transacao;

    String analista;
    String proprietario;
    String outroCidadao;
    String cpfProprietario;

    @BeforeEach
    void usuarios() {
        cpfProprietario = String.valueOf(10_000_000_000L + System.nanoTime() % 89_999_999_999L);
        analista = usuario("analista-iptu", "Ana Analista", "11111111111",
                Map.of(UNIDADE_FAZENDA, List.of("IPTU_ANALISTA")));
        proprietario = usuario("prop-" + cpfProprietario, "Paulo Proprietário", cpfProprietario, Map.of());
        outroCidadao = usuario("outro", "Olga Outra", "99999999999", Map.of());
    }

    @Test
    void lancaExercicioEmiteGuiaPelaFilaEDefereIsencao() throws Exception {
        String inscricao = "INSC-" + cpfProprietario;
        mvc.perform(como(post("/api/v1/iptu/imoveis"), analista, UNIDADE_FAZENDA)
                .contentType(MediaType.APPLICATION_JSON)
                .content(corpo(Map.of("inscricao", inscricao, "endereco", "Rua A, 10", "finalidade", "RESIDENCIAL",
                        "valorVenal", 200000, "cpfProprietario", cpfProprietario, "nomeProprietario", "Paulo"))))
                .andExpect(status().isCreated());

        mvc.perform(como(post("/api/v1/iptu/lancamentos/exercicios/" + EXERCICIO), analista, UNIDADE_FAZENDA)
                .param("vencimento", EXERCICIO + "-03-31"))
                .andExpect(status().isOk());

        // Faixa de 150 mil a 500 mil: alíquota de 1%.
        JsonNode lancamentos = lerJson(mvc.perform(como(get("/api/v1/iptu/lancamentos/meus"), proprietario)
                .param("exercicio", String.valueOf(EXERCICIO))).andExpect(status().isOk()).andReturn()
                .getResponse().getContentAsString());
        assertThat(lancamentos).hasSize(1);
        assertThat(lancamentos.get(0).get("valor").decimalValue()).isEqualByComparingTo("2000.00");
        long lancamentoId = lancamentos.get(0).get("id").asLong();

        // Guia: solicitada de forma síncrona, emitida pela fila.
        JsonNode guia = lerJson(mvc.perform(como(post("/api/v1/iptu/lancamentos/" + lancamentoId + "/guias"),
                proprietario)).andExpect(status().isAccepted()).andReturn().getResponse().getContentAsString());
        assertThat(guia.get("situacao").asString()).isEqualTo("SOLICITADA");
        long guiaId = guia.get("id").asLong();

        List<TarefaReservada> reservadas = transacao.execute(s -> fila.reservar(10, java.time.Duration.ofMinutes(1)));
        assertThat(reservadas).extracting(TarefaReservada::tipo).contains("IPTU_EMISSAO_GUIA");
        reservadas.forEach(despachante::processar);

        mvc.perform(como(get("/api/v1/iptu/guias/" + guiaId), proprietario))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.situacao").value("EMITIDA"))
                .andExpect(jsonPath("$.codigoBarras").isNotEmpty());

        // Nova solicitação devolve a mesma guia, sem nova cobrança.
        mvc.perform(como(post("/api/v1/iptu/lancamentos/" + lancamentoId + "/guias"), proprietario))
                .andExpect(jsonPath("$.id").value(guiaId));

        // Outro cidadão não enxerga a guia.
        mvc.perform(como(get("/api/v1/iptu/guias/" + guiaId), outroCidadao)).andExpect(status().isNotFound());

        // Isenção: aberta pelo proprietário, deferida pelo analista.
        JsonNode pedido = lerJson(mvc.perform(como(post("/api/v1/iptu/isencoes"), proprietario)
                .contentType(MediaType.APPLICATION_JSON)
                .content(corpo(Map.of("lancamentoId", lancamentoId, "motivo", "APOSENTADO_UNICO_IMOVEL",
                        "justificativa", "Aposentado com um único imóvel", "documentoChave", "documentos/x.pdf"))))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());
        long pedidoId = pedido.get("id").asLong();

        // Sem unidade ativa, o analista é só cidadão.
        mvc.perform(como(post("/api/v1/iptu/isencoes/" + pedidoId + "/deferimento"), analista)
                .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());

        mvc.perform(como(post("/api/v1/iptu/isencoes/" + pedidoId + "/deferimento"), analista, UNIDADE_FAZENDA)
                .contentType(MediaType.APPLICATION_JSON).content(corpo(Map.of("fundamento", "Requisitos atendidos"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.situacao").value("DEFERIDO"));

        mvc.perform(como(get("/api/v1/iptu/lancamentos/" + lancamentoId), proprietario))
                .andExpect(jsonPath("$.isento").value(true));

        // Decisão final não pode ser alterada.
        mvc.perform(como(post("/api/v1/iptu/isencoes/" + pedidoId + "/indeferimento"), analista, UNIDADE_FAZENDA)
                .contentType(MediaType.APPLICATION_JSON).content(corpo(Map.of("fundamento", "Engano"))))
                .andExpect(status().isUnprocessableContent());

        // Envers: criação e deferimento, com autores.
        mvc.perform(como(get("/api/v1/iptu/isencoes/" + pedidoId + "/versoes"), analista, UNIDADE_FAZENDA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].operacao").value("ADD"))
                .andExpect(jsonPath("$[0].autor").value("prop-" + cpfProprietario))
                .andExpect(jsonPath("$[1].situacao").value("DEFERIDO"))
                .andExpect(jsonPath("$[1].autor").value("analista-iptu"));

        // Trilha de ações de negócio.
        mvc.perform(como(get("/api/v1/iptu/isencoes/" + pedidoId + "/acoes"), proprietario))
                .andExpect(jsonPath("$[*].tipo").value(org.hamcrest.Matchers.contains("ABERTURA_ISENCAO",
                        "DEFERIMENTO_ISENCAO")));
    }

    @Test
    void unidadeQueNaoConstaDoTokenERecusada() throws Exception {
        mvc.perform(como(get("/api/v1/iptu/imoveis"), analista, UNIDADE_EDUCACAO))
                .andExpect(status().isForbidden());
    }

    @Test
    void semTokenERecusado() throws Exception {
        mvc.perform(get("/api/v1/iptu/imoveis/meus")).andExpect(status().isUnauthorized());
    }

    @Test
    void dadosInvalidosDevolvemErroPadronizado() throws Exception {
        mvc.perform(como(post("/api/v1/iptu/imoveis"), analista, UNIDADE_FAZENDA)
                .contentType(MediaType.APPLICATION_JSON).content("{\"inscricao\": \"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value("Dados inválidos"))
                .andExpect(jsonPath("$.campos[?(@.campo == 'cpfProprietario')]").exists());
    }

    private JsonNode lerJson(String texto) {
        return json.readTree(texto);
    }
}

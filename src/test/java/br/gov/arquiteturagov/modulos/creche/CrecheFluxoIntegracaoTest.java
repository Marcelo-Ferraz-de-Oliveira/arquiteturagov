package br.gov.arquiteturagov.modulos.creche;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.MediaType;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.transaction.support.TransactionTemplate;

import br.gov.arquiteturagov.TesteIntegracaoBase;
import br.gov.arquiteturagov.modulos.creche.configuracao.CrecheBanco;
import br.gov.arquiteturagov.plataforma.fila.DespachanteFila;
import br.gov.arquiteturagov.plataforma.fila.FilaPersistente;
import br.gov.arquiteturagov.plataforma.fila.TarefaReservada;
import tools.jackson.databind.JsonNode;

/** Fluxos do módulo Creche pela API, com banco real separado do IPTU. */
class CrecheFluxoIntegracaoTest extends TesteIntegracaoBase {

    @Autowired
    @Qualifier("crecheFila")
    FilaPersistente fila;

    @Autowired
    @Qualifier("crecheDespachante")
    DespachanteFila despachante;

    @Autowired
    @Qualifier(CrecheBanco.TEMPLATE_TRANSACAO)
    TransactionTemplate transacao;

    String analista;
    String responsavelA;
    String responsavelB;

    @BeforeEach
    void usuarios() {
        analista = usuario("analista-creche", "Carla Analista", "22222222222",
                Map.of(UNIDADE_EDUCACAO, List.of("CRECHE_ANALISTA")));
        responsavelA = usuario("resp-a", "Responsável A", "33333333333", Map.of());
        responsavelB = usuario("resp-b", "Responsável B", "44444444444", Map.of());
    }

    @Test
    void classificaPorRendaConvocaAteOLimiteDeVagasENotificaPelaFila() throws Exception {
        long unidadeId = criarUnidade(1);

        // A tem renda per capita alta; B, baixa. B deve ficar à frente mesmo inscrita depois.
        long inscricaoA = inscrever(responsavelA, unidadeId, "Ana", 12000, 3).get("id").asLong();
        JsonNode b = inscrever(responsavelB, unidadeId, "Bruno", 1200, 4);
        long inscricaoB = b.get("id").asLong();
        String protocoloB = b.get("protocolo").asString();

        for (long id : List.of(inscricaoA, inscricaoB)) {
            mvc.perform(como(post("/api/v1/creche/inscricoes/" + id + "/deferimento"), analista, UNIDADE_EDUCACAO))
                    .andExpect(status().isOk());
        }

        // Consulta pública, sem login e sem dados pessoais.
        mvc.perform(get("/api/v1/public/creche/inscricoes/" + protocoloB))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.posicao").value(1))
                .andExpect(jsonPath("$.situacao").value("NA_FILA"))
                .andExpect(jsonPath("$.nomeCrianca").doesNotExist());

        // Pede 5 convocações, mas a unidade só tem 1 vaga.
        mvc.perform(como(post("/api/v1/creche/unidades/" + unidadeId + "/convocacoes"), analista, UNIDADE_EDUCACAO)
                .contentType(MediaType.APPLICATION_JSON).content(corpo(Map.of("quantidade", 5))))
                .andExpect(jsonPath("$.convocadas").value(1));

        mvc.perform(como(get("/api/v1/creche/inscricoes/" + inscricaoB), responsavelB))
                .andExpect(jsonPath("$.situacao").value("CONVOCADA"))
                .andExpect(jsonPath("$.prazoMatricula").isNotEmpty());
        mvc.perform(como(get("/api/v1/creche/inscricoes/" + inscricaoA), responsavelA))
                .andExpect(jsonPath("$.situacao").value("NA_FILA"))
                .andExpect(jsonPath("$.posicao").value(1));

        // E-mail gravado como tarefa na mesma transação da convocação e enviado pela fila.
        List<TarefaReservada> reservadas = transacao.execute(s -> fila.reservar(10, Duration.ofMinutes(1)));
        assertThat(reservadas).extracting(TarefaReservada::tipo).containsExactly("CRECHE_EMAIL_CONVOCACAO");
        reservadas.forEach(despachante::processar);

        ArgumentCaptor<SimpleMailMessage> mensagem = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(email).send(mensagem.capture());
        assertThat(mensagem.getValue().getTo()).containsExactly("resp-b-email@exemplo.gov.br");
        assertThat(mensagem.getValue().getText()).contains(protocoloB);
        assertThat(fila.situacao(reservadas.get(0).id())).isEqualTo("CONCLUIDA");

        // Um responsável não enxerga a inscrição do outro.
        mvc.perform(como(get("/api/v1/creche/inscricoes/" + inscricaoA), responsavelB))
                .andExpect(status().isNotFound());
    }

    @Test
    void recusaCriancaAcimaDaIdadeEInscricaoDuplicada() throws Exception {
        long unidadeId = criarUnidade(10);
        mvc.perform(como(post("/api/v1/creche/inscricoes"), responsavelA)
                .contentType(MediaType.APPLICATION_JSON)
                .content(corpo(dadosInscricao(unidadeId, "Velho", LocalDate.now().minusYears(5), 3000, 3))))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.mensagem").value(org.hamcrest.Matchers.containsString("idade máxima")));

        LocalDate nascimento = LocalDate.now().minusMonths(10);
        mvc.perform(como(post("/api/v1/creche/inscricoes"), responsavelA).contentType(MediaType.APPLICATION_JSON)
                .content(corpo(dadosInscricao(unidadeId, "Duda", nascimento, 3000, 3))))
                .andExpect(status().isCreated());
        mvc.perform(como(post("/api/v1/creche/inscricoes"), responsavelA).contentType(MediaType.APPLICATION_JSON)
                .content(corpo(dadosInscricao(unidadeId, "duda", nascimento, 3000, 3))))
                .andExpect(status().isUnprocessableContent());
    }

    @Test
    void cidadaoNaoCadastraUnidade() throws Exception {
        mvc.perform(como(post("/api/v1/creche/unidades"), responsavelA).contentType(MediaType.APPLICATION_JSON)
                .content(corpo(Map.of("codigo", "X", "nome", "X", "endereco", "X", "vagas", 1))))
                .andExpect(status().isForbidden());
    }

    private long criarUnidade(int vagas) throws Exception {
        String codigo = "U" + System.nanoTime() % 1_000_000_000L;
        String resposta = mvc.perform(como(post("/api/v1/creche/unidades"), analista, UNIDADE_EDUCACAO)
                .contentType(MediaType.APPLICATION_JSON)
                .content(corpo(Map.of("codigo", codigo, "nome", "CEI " + codigo, "endereco", "Rua B, 20",
                        "vagas", vagas))))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return json.readTree(resposta).get("id").asLong();
    }

    private JsonNode inscrever(String token, long unidadeId, String crianca, int renda, int pessoas) throws Exception {
        String resposta = mvc.perform(como(post("/api/v1/creche/inscricoes"), token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(corpo(dadosInscricao(unidadeId, crianca + System.nanoTime(), LocalDate.now().minusMonths(8),
                        renda, pessoas))))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return json.readTree(resposta);
    }

    private Map<String, Object> dadosInscricao(long unidadeId, String crianca, LocalDate nascimento, int renda,
            int pessoas) {
        String emailResponsavel = emailDe(crianca);
        return Map.of("unidadeId", unidadeId, "nomeCrianca", crianca, "dataNascimento", nascimento.toString(),
                "emailResponsavel", emailResponsavel, "rendaFamiliar", renda, "pessoasFamilia", pessoas,
                "irmaoNaUnidade", false, "documentoChave", "documentos/comprovante.pdf");
    }

    /** E-mail previsível por responsável, para conferir o destinatário. */
    private static String emailDe(String crianca) {
        return crianca.startsWith("Ana") ? "resp-a-email@exemplo.gov.br" : "resp-b-email@exemplo.gov.br";
    }
}

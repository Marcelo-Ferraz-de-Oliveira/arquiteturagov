package br.gov.arquiteturagov.modulos.creche.inscricao;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.gov.arquiteturagov.modulos.creche.classificacao.ClassificadorFilaEspera;
import br.gov.arquiteturagov.modulos.creche.configuracao.CrecheBanco;
import br.gov.arquiteturagov.modulos.creche.configuracao.PropriedadesCreche;
import br.gov.arquiteturagov.modulos.creche.unidade.UnidadeEducacional;
import br.gov.arquiteturagov.modulos.creche.unidade.UnidadeEducacionalRepository;
import br.gov.arquiteturagov.plataforma.auditoria.RegistroAcoes;
import br.gov.arquiteturagov.plataforma.erro.RecursoNaoEncontradoException;
import br.gov.arquiteturagov.plataforma.fila.FilaPersistente;

/** Classificação da fila de espera, convocações e expiração de prazos de matrícula. */
@Service
public class FilaEsperaService {

    private static final List<SituacaoInscricao> OCUPAM_VAGA = List.of(SituacaoInscricao.CONVOCADA,
            SituacaoInscricao.MATRICULADA);

    private final InscricaoRepository inscricoes;
    private final UnidadeEducacionalRepository unidades;
    private final FilaPersistente fila;
    private final RegistroAcoes acoes;
    private final PropriedadesCreche propriedades;
    private final ClassificadorFilaEspera classificador;

    public FilaEsperaService(InscricaoRepository inscricoes, UnidadeEducacionalRepository unidades,
            @Qualifier("crecheFila") FilaPersistente fila, @Qualifier("crecheRegistroAcoes") RegistroAcoes acoes,
            PropriedadesCreche propriedades) {
        this.inscricoes = inscricoes;
        this.unidades = unidades;
        this.fila = fila;
        this.acoes = acoes;
        this.propriedades = propriedades;
        this.classificador = new ClassificadorFilaEspera(propriedades.rendaPerCapitaReferencia());
    }

    /** Recalcula pontuação e posição das inscrições na fila da unidade. */
    @Transactional(CrecheBanco.TRANSACOES)
    public void reclassificar(Long unidadeId) {
        List<Inscricao> naFila = inscricoes.findByUnidadeIdAndSituacao(unidadeId, SituacaoInscricao.NA_FILA);
        Map<Long, Inscricao> porId = naFila.stream().collect(Collectors.toMap(Inscricao::getId, Function.identity()));
        List<ClassificadorFilaEspera.Candidata> candidatas = naFila.stream()
                .map(i -> new ClassificadorFilaEspera.Candidata(i.getId(), i.getRendaFamiliar(), i.getPessoasFamilia(),
                        i.isIrmaoNaUnidade(), i.getInscritaEm()))
                .toList();
        for (ClassificadorFilaEspera.Classificacao c : classificador.classificar(candidatas)) {
            porId.get(c.id()).classificar(c.pontuacao(), c.posicao());
        }
    }

    @Transactional(CrecheBanco.TRANSACOES)
    public void reclassificarTodas() {
        unidades.findAll().forEach(u -> reclassificar(u.getId()));
    }

    /**
     * Convoca as primeiras inscrições da fila, limitado às vagas livres. Cada convocação gera, na mesma
     * transação, uma tarefa de envio de e-mail.
     *
     * @return quantidade convocada
     */
    @Transactional(CrecheBanco.TRANSACOES)
    public int convocar(Long unidadeId, int quantidade) {
        UnidadeEducacional unidade = unidades.findById(unidadeId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Unidade", unidadeId));
        reclassificar(unidadeId);
        long ocupadas = inscricoes.countByUnidadeIdAndSituacaoIn(unidadeId, OCUPAM_VAGA);
        int livres = (int) Math.max(0, unidade.getVagas() - ocupadas);
        List<Inscricao> proximas = inscricoes.findByUnidadeIdAndSituacaoOrderByPosicao(unidadeId,
                SituacaoInscricao.NA_FILA).stream().limit(Math.min(quantidade, livres)).toList();

        LocalDate prazo = LocalDate.now().plusDays(propriedades.diasParaMatricula());
        for (Inscricao inscricao : proximas) {
            inscricao.convocar(prazo);
            fila.enfileirar(ProcessadorEmailConvocacao.TIPO, "email-convocacao-" + inscricao.getId(),
                    Map.of("inscricaoId", inscricao.getId()));
            acoes.registrar("CONVOCACAO", "inscricao", inscricao.getId(),
                    "Convocada para matrícula até " + prazo, null);
        }
        reclassificar(unidadeId);
        return proximas.size();
    }

    /** Encerra convocações com prazo vencido e libera as vagas. */
    @Transactional(CrecheBanco.TRANSACOES)
    public int expirarConvocacoes(LocalDate hoje) {
        List<Inscricao> vencidas = inscricoes.findBySituacaoAndPrazoMatriculaBefore(SituacaoInscricao.CONVOCADA, hoje);
        for (Inscricao inscricao : vencidas) {
            inscricao.desistir("Prazo de matrícula expirado");
            acoes.registrar("EXPIRACAO_CONVOCACAO", "inscricao", inscricao.getId(),
                    "Matrícula não efetivada até " + inscricao.getPrazoMatricula(), null);
        }
        return vencidas.size();
    }
}

package br.gov.arquiteturagov.modulos.creche.inscricao;

import java.security.SecureRandom;
import java.time.LocalDate;
import java.time.Period;
import java.time.Year;
import java.util.List;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.gov.arquiteturagov.modulos.creche.configuracao.CrecheBanco;
import br.gov.arquiteturagov.modulos.creche.configuracao.PropriedadesCreche;
import br.gov.arquiteturagov.modulos.creche.unidade.UnidadeEducacional;
import br.gov.arquiteturagov.modulos.creche.unidade.UnidadeEducacionalRepository;
import br.gov.arquiteturagov.plataforma.auditoria.RegistroAcoes;
import br.gov.arquiteturagov.plataforma.documento.ArmazenamentoDocumentos;
import br.gov.arquiteturagov.plataforma.erro.RecursoNaoEncontradoException;
import br.gov.arquiteturagov.plataforma.erro.RegraNegocioException;
import br.gov.arquiteturagov.plataforma.seguranca.Autoridades;
import br.gov.arquiteturagov.plataforma.seguranca.UsuarioAtual;
import br.gov.arquiteturagov.plataforma.seguranca.UsuarioAutenticado;

@Service
public class InscricaoService {

    private static final String ENTIDADE = "inscricao";
    private static final char[] ALFABETO_PROTOCOLO = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789".toCharArray();
    private static final SecureRandom ALEATORIO = new SecureRandom();

    private final InscricaoRepository inscricoes;
    private final UnidadeEducacionalRepository unidades;
    private final FilaEsperaService filaEspera;
    private final ArmazenamentoDocumentos armazenamento;
    private final RegistroAcoes acoes;
    private final UsuarioAtual usuario;
    private final PropriedadesCreche propriedades;

    public InscricaoService(InscricaoRepository inscricoes, UnidadeEducacionalRepository unidades,
            FilaEsperaService filaEspera, ArmazenamentoDocumentos armazenamento,
            @Qualifier("crecheRegistroAcoes") RegistroAcoes acoes, UsuarioAtual usuario,
            PropriedadesCreche propriedades) {
        this.inscricoes = inscricoes;
        this.unidades = unidades;
        this.filaEspera = filaEspera;
        this.armazenamento = armazenamento;
        this.acoes = acoes;
        this.usuario = usuario;
        this.propriedades = propriedades;
    }

    @Transactional(CrecheBanco.TRANSACOES)
    public InscricaoDtos.Resposta inscrever(InscricaoDtos.Criacao dados) {
        UsuarioAutenticado responsavel = usuario.obter();
        UnidadeEducacional unidade = unidades.findById(dados.unidadeId())
                .orElseThrow(() -> new RecursoNaoEncontradoException("Unidade", dados.unidadeId()));

        Period idade = Period.between(dados.dataNascimento(), LocalDate.now());
        if (idade.toTotalMonths() > propriedades.idadeMaximaMeses()) {
            throw new RegraNegocioException("A criança excede a idade máxima para creche ("
                    + propriedades.idadeMaximaMeses() + " meses)");
        }
        if (inscricoes.existsByCpfResponsavelAndNomeCriancaIgnoreCaseAndDataNascimentoAndSituacaoIn(responsavel.cpf(),
                dados.nomeCrianca().trim(), dados.dataNascimento(), SituacaoInscricao.ATIVAS)) {
            throw new RegraNegocioException("A criança já possui inscrição ativa");
        }
        armazenamento.exigirExistencia(dados.documentoChave());

        Inscricao inscricao = inscricoes.save(new Inscricao(gerarProtocolo(), unidade, dados.nomeCrianca().trim(),
                dados.dataNascimento(), responsavel.cpf(), responsavel.nome(), dados.emailResponsavel(),
                dados.rendaFamiliar(), dados.pessoasFamilia(), dados.irmaoNaUnidade(), dados.documentoChave()));
        acoes.registrar("INSCRICAO", ENTIDADE, inscricao.getId(),
                "Inscrição " + inscricao.getProtocolo() + " na unidade " + unidade.getNome(), null);
        return InscricaoDtos.Resposta.de(inscricao);
    }

    @Transactional(CrecheBanco.TRANSACOES)
    public InscricaoDtos.Resposta deferir(Long id) {
        Inscricao inscricao = obterVisivel(id);
        InscricaoDtos.Resposta anterior = InscricaoDtos.Resposta.de(inscricao);
        inscricao.deferir();
        acoes.registrar("DEFERIMENTO", ENTIDADE, id, "Documentação conferida; inscrição incluída na fila", anterior);
        filaEspera.reclassificar(inscricao.getUnidade().getId());
        return InscricaoDtos.Resposta.de(inscricao);
    }

    @Transactional(CrecheBanco.TRANSACOES)
    public InscricaoDtos.Resposta indeferir(Long id, String motivo) {
        Inscricao inscricao = obterVisivel(id);
        InscricaoDtos.Resposta anterior = InscricaoDtos.Resposta.de(inscricao);
        inscricao.indeferir(motivo);
        acoes.registrar("INDEFERIMENTO", ENTIDADE, id, "Inscrição indeferida: " + motivo, anterior);
        return InscricaoDtos.Resposta.de(inscricao);
    }

    @Transactional(CrecheBanco.TRANSACOES)
    public InscricaoDtos.Resposta matricular(Long id) {
        Inscricao inscricao = obterVisivel(id);
        InscricaoDtos.Resposta anterior = InscricaoDtos.Resposta.de(inscricao);
        inscricao.matricular();
        acoes.registrar("MATRICULA", ENTIDADE, id, "Matrícula efetivada", anterior);
        return InscricaoDtos.Resposta.de(inscricao);
    }

    /** Desistência pelo próprio responsável ou registrada por analista. */
    @Transactional(CrecheBanco.TRANSACOES)
    public InscricaoDtos.Resposta desistir(Long id, String motivo) {
        Inscricao inscricao = obterVisivel(id);
        InscricaoDtos.Resposta anterior = InscricaoDtos.Resposta.de(inscricao);
        boolean estavaNaFila = inscricao.getSituacao() == SituacaoInscricao.NA_FILA;
        inscricao.desistir(motivo == null || motivo.isBlank() ? "Desistência do responsável" : motivo);
        acoes.registrar("DESISTENCIA", ENTIDADE, id, inscricao.getMotivoDecisao(), anterior);
        if (estavaNaFila) {
            filaEspera.reclassificar(inscricao.getUnidade().getId());
        }
        return InscricaoDtos.Resposta.de(inscricao);
    }

    @Transactional(value = CrecheBanco.TRANSACOES, readOnly = true)
    public Page<InscricaoDtos.Resposta> listar(Long unidadeId, SituacaoInscricao situacao, String protocolo,
            Pageable paginacao) {
        return inscricoes.findAll(InscricaoSpecs.filtros(unidadeId, situacao, protocolo), paginacao)
                .map(InscricaoDtos.Resposta::de);
    }

    @Transactional(value = CrecheBanco.TRANSACOES, readOnly = true)
    public List<InscricaoDtos.Resposta> listarMinhas() {
        return inscricoes.findByCpfResponsavelOrderByInscritaEmDesc(usuario.obter().cpf()).stream()
                .map(InscricaoDtos.Resposta::de).toList();
    }

    @Transactional(value = CrecheBanco.TRANSACOES, readOnly = true)
    public InscricaoDtos.Resposta obter(Long id) {
        return InscricaoDtos.Resposta.de(obterVisivel(id));
    }

    @Transactional(value = CrecheBanco.TRANSACOES, readOnly = true)
    public List<RegistroAcoes.Acao> acoes(Long id) {
        obterVisivel(id);
        return acoes.listar(ENTIDADE, id);
    }

    @Transactional(value = CrecheBanco.TRANSACOES, readOnly = true)
    public InscricaoDtos.ConsultaPublica consultarPorProtocolo(String protocolo) {
        return inscricoes.findByProtocolo(protocolo.trim().toUpperCase())
                .map(InscricaoDtos.ConsultaPublica::de)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Inscrição", protocolo));
    }

    /** Inscrição visível ao usuário: o responsável ou um analista de creche. Para os demais, não existe. */
    private Inscricao obterVisivel(Long id) {
        Inscricao inscricao = inscricoes.findById(id).orElseThrow(() -> new RecursoNaoEncontradoException("Inscrição", id));
        boolean responsavel = inscricao.getCpfResponsavel().equals(usuario.obter().cpf());
        if (!responsavel && !usuario.possui(Autoridades.CRECHE_ANALISTA)) {
            throw new RecursoNaoEncontradoException("Inscrição", id);
        }
        return inscricao;
    }

    /** Protocolo não sequencial (por exemplo, {@code CR2026-7KQ4M9XA}), para não permitir enumeração. */
    private static String gerarProtocolo() {
        StringBuilder sufixo = new StringBuilder(8);
        for (int i = 0; i < 8; i++) {
            sufixo.append(ALFABETO_PROTOCOLO[ALEATORIO.nextInt(ALFABETO_PROTOCOLO.length)]);
        }
        return "CR" + Year.now().getValue() + "-" + sufixo;
    }
}

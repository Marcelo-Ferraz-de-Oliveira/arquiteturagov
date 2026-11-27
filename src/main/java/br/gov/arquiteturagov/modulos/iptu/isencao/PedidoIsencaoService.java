package br.gov.arquiteturagov.modulos.iptu.isencao;

import java.time.Instant;
import java.util.List;

import org.hibernate.envers.AuditReaderFactory;
import org.hibernate.envers.RevisionType;
import org.hibernate.envers.query.AuditEntity;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.gov.arquiteturagov.modulos.iptu.auditoria.IptuRevisao;
import br.gov.arquiteturagov.modulos.iptu.configuracao.IptuBanco;
import br.gov.arquiteturagov.modulos.iptu.lancamento.Lancamento;
import br.gov.arquiteturagov.modulos.iptu.lancamento.LancamentoService;
import br.gov.arquiteturagov.plataforma.auditoria.RegistroAcoes;
import br.gov.arquiteturagov.plataforma.documento.ArmazenamentoDocumentos;
import br.gov.arquiteturagov.plataforma.erro.RecursoNaoEncontradoException;
import br.gov.arquiteturagov.plataforma.erro.RegraNegocioException;
import br.gov.arquiteturagov.plataforma.seguranca.Autoridades;
import br.gov.arquiteturagov.plataforma.seguranca.UsuarioAtual;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

@Service
public class PedidoIsencaoService {

    private static final String ENTIDADE = "pedido_isencao";

    private final PedidoIsencaoRepository pedidos;
    private final LancamentoService lancamentos;
    private final ArmazenamentoDocumentos armazenamento;
    private final RegistroAcoes acoes;
    private final UsuarioAtual usuario;

    @PersistenceContext(unitName = IptuBanco.MODULO)
    private EntityManager em;

    public PedidoIsencaoService(PedidoIsencaoRepository pedidos, LancamentoService lancamentos,
            ArmazenamentoDocumentos armazenamento, @Qualifier("iptuRegistroAcoes") RegistroAcoes acoes,
            UsuarioAtual usuario) {
        this.pedidos = pedidos;
        this.lancamentos = lancamentos;
        this.armazenamento = armazenamento;
        this.acoes = acoes;
        this.usuario = usuario;
    }

    @Transactional(IptuBanco.TRANSACOES)
    public PedidoIsencaoDtos.Resposta abrir(PedidoIsencaoDtos.Abertura dados) {
        String cpf = usuario.obter().cpf();
        Lancamento lancamento = lancamentos.obterVisivel(dados.lancamentoId());
        if (!lancamento.getImovel().getCpfProprietario().equals(cpf)) {
            throw new RegraNegocioException("Somente o proprietário pode pedir isenção");
        }
        if (lancamento.isIsento()) {
            throw new RegraNegocioException("O lançamento já está isento");
        }
        if (pedidos.existsByLancamentoIdAndSituacao(lancamento.getId(), SituacaoPedidoIsencao.EM_ANALISE)) {
            throw new RegraNegocioException("Já existe pedido de isenção em análise para este lançamento");
        }
        armazenamento.exigirExistencia(dados.documentoChave());

        PedidoIsencao pedido = pedidos.save(new PedidoIsencao(lancamento, cpf, dados.motivo(), dados.justificativa(),
                dados.documentoChave()));
        acoes.registrar("ABERTURA_ISENCAO", ENTIDADE, pedido.getId(),
                "Pedido de isenção aberto para o imóvel " + lancamento.getImovel().getInscricao(), null);
        return PedidoIsencaoDtos.Resposta.de(pedido);
    }

    @Transactional(IptuBanco.TRANSACOES)
    public PedidoIsencaoDtos.Resposta deferir(Long id, String fundamento) {
        PedidoIsencao pedido = obterVisivel(id);
        PedidoIsencaoDtos.Resposta anterior = PedidoIsencaoDtos.Resposta.de(pedido);
        pedido.deferir(fundamento);
        acoes.registrar("DEFERIMENTO_ISENCAO", ENTIDADE, id, "Pedido de isenção deferido", anterior);
        return PedidoIsencaoDtos.Resposta.de(pedido);
    }

    @Transactional(IptuBanco.TRANSACOES)
    public PedidoIsencaoDtos.Resposta indeferir(Long id, String fundamento) {
        PedidoIsencao pedido = obterVisivel(id);
        PedidoIsencaoDtos.Resposta anterior = PedidoIsencaoDtos.Resposta.de(pedido);
        pedido.indeferir(fundamento);
        acoes.registrar("INDEFERIMENTO_ISENCAO", ENTIDADE, id, "Pedido de isenção indeferido: " + fundamento, anterior);
        return PedidoIsencaoDtos.Resposta.de(pedido);
    }

    @Transactional(IptuBanco.TRANSACOES)
    public PedidoIsencaoDtos.Resposta cancelar(Long id) {
        PedidoIsencao pedido = obterVisivel(id);
        if (!pedido.getCpfRequerente().equals(usuario.obter().cpf())) {
            throw new RegraNegocioException("Somente o requerente pode cancelar o pedido");
        }
        PedidoIsencaoDtos.Resposta anterior = PedidoIsencaoDtos.Resposta.de(pedido);
        pedido.cancelar();
        acoes.registrar("CANCELAMENTO_ISENCAO", ENTIDADE, id, "Pedido de isenção cancelado pelo requerente", anterior);
        return PedidoIsencaoDtos.Resposta.de(pedido);
    }

    @Transactional(value = IptuBanco.TRANSACOES, readOnly = true)
    public Page<PedidoIsencaoDtos.Resposta> listar(SituacaoPedidoIsencao situacao, Integer exercicio, String inscricao,
            Pageable paginacao) {
        return pedidos.findAll(PedidoIsencaoSpecs.filtros(situacao, exercicio, inscricao), paginacao)
                .map(PedidoIsencaoDtos.Resposta::de);
    }

    @Transactional(value = IptuBanco.TRANSACOES, readOnly = true)
    public List<PedidoIsencaoDtos.Resposta> listarMeus() {
        return pedidos.findByCpfRequerenteOrderByAbertoEmDesc(usuario.obter().cpf()).stream()
                .map(PedidoIsencaoDtos.Resposta::de).toList();
    }

    @Transactional(value = IptuBanco.TRANSACOES, readOnly = true)
    public PedidoIsencaoDtos.Resposta obter(Long id) {
        return PedidoIsencaoDtos.Resposta.de(obterVisivel(id));
    }

    @Transactional(value = IptuBanco.TRANSACOES, readOnly = true)
    public List<RegistroAcoes.Acao> acoes(Long id) {
        obterVisivel(id);
        return acoes.listar(ENTIDADE, id);
    }

    /** Versões do pedido gravadas pelo Envers, da mais antiga para a mais recente. */
    @Transactional(value = IptuBanco.TRANSACOES, readOnly = true)
    public List<PedidoIsencaoDtos.Versao> versoes(Long id) {
        obterVisivel(id);
        @SuppressWarnings("unchecked")
        List<Object[]> linhas = AuditReaderFactory.get(em).createQuery()
                .forRevisionsOfEntity(PedidoIsencao.class, false, true)
                .add(AuditEntity.id().eq(id))
                .addOrder(AuditEntity.revisionNumber().asc())
                .getResultList();
        return linhas.stream().map(linha -> {
            PedidoIsencao versao = (PedidoIsencao) linha[0];
            IptuRevisao revisao = (IptuRevisao) linha[1];
            RevisionType tipo = (RevisionType) linha[2];
            return new PedidoIsencaoDtos.Versao(revisao.getId(), Instant.ofEpochMilli(revisao.getMomento()),
                    revisao.getAutor(), tipo.name(), versao.getSituacao(), versao.getFundamentoDecisao());
        }).toList();
    }

    /** Pedido visível ao usuário: o requerente ou um analista de IPTU. Para os demais, não existe. */
    private PedidoIsencao obterVisivel(Long id) {
        PedidoIsencao pedido = pedidos.findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Pedido de isenção", id));
        boolean requerente = pedido.getCpfRequerente().equals(usuario.obter().cpf());
        if (!requerente && !usuario.possui(Autoridades.IPTU_ANALISTA)) {
            throw new RecursoNaoEncontradoException("Pedido de isenção", id);
        }
        return pedido;
    }
}

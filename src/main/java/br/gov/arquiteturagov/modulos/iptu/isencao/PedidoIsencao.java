package br.gov.arquiteturagov.modulos.iptu.isencao;

import java.time.Instant;

import org.hibernate.envers.Audited;
import org.hibernate.envers.RelationTargetAuditMode;

import br.gov.arquiteturagov.modulos.iptu.lancamento.Lancamento;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Pedido de isenção de IPTU feito pelo proprietário.
 *
 * <p>A situação só muda pelos métodos de transição, que validam a máquina de estados. Cada versão é
 * guardada pelo Envers ({@code pedido_isencao_aud}).
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Audited
@Entity
@Table(name = "pedido_isencao")
public class PedidoIsencao {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Audited(targetAuditMode = RelationTargetAuditMode.NOT_AUDITED)
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "lancamento_id", nullable = false)
    private Lancamento lancamento;

    @Column(nullable = false, length = 11)
    private String cpfRequerente;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40)
    private MotivoIsencao motivo;

    @Column(nullable = false, length = 2000)
    private String justificativa;

    /** Chave do comprovante no armazenamento de objetos. */
    @Column(nullable = false, length = 200)
    private String documentoChave;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SituacaoPedidoIsencao situacao;

    @Column(length = 2000)
    private String fundamentoDecisao;

    @Column(nullable = false)
    private Instant abertoEm;

    private Instant decididoEm;

    public PedidoIsencao(Lancamento lancamento, String cpfRequerente, MotivoIsencao motivo, String justificativa,
            String documentoChave) {
        this.lancamento = lancamento;
        this.cpfRequerente = cpfRequerente;
        this.motivo = motivo;
        this.justificativa = justificativa;
        this.documentoChave = documentoChave;
        this.situacao = SituacaoPedidoIsencao.EM_ANALISE;
        this.abertoEm = Instant.now();
    }

    public void deferir(String fundamento) {
        decidir(SituacaoPedidoIsencao.DEFERIDO, fundamento);
        lancamento.setIsento(true);
    }

    public void indeferir(String fundamento) {
        if (fundamento == null || fundamento.isBlank()) {
            throw new br.gov.arquiteturagov.plataforma.erro.RegraNegocioException("O indeferimento exige fundamento");
        }
        decidir(SituacaoPedidoIsencao.INDEFERIDO, fundamento);
    }

    public void cancelar() {
        situacao.validarTransicao(SituacaoPedidoIsencao.CANCELADO);
        situacao = SituacaoPedidoIsencao.CANCELADO;
        decididoEm = Instant.now();
    }

    private void decidir(SituacaoPedidoIsencao destino, String fundamento) {
        situacao.validarTransicao(destino);
        situacao = destino;
        fundamentoDecisao = fundamento;
        decididoEm = Instant.now();
    }

    public enum MotivoIsencao {
        APOSENTADO_UNICO_IMOVEL,
        BAIXA_RENDA_UNICO_IMOVEL,
        PESSOA_COM_DEFICIENCIA,
        ENTIDADE_SEM_FINS_LUCRATIVOS
    }
}

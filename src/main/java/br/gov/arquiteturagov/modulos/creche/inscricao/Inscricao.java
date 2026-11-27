package br.gov.arquiteturagov.modulos.creche.inscricao;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

import org.hibernate.envers.Audited;
import org.hibernate.envers.NotAudited;
import org.hibernate.envers.RelationTargetAuditMode;

import br.gov.arquiteturagov.modulos.creche.unidade.UnidadeEducacional;
import br.gov.arquiteturagov.plataforma.erro.RegraNegocioException;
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
 * Inscrição de uma criança na fila de espera de uma creche.
 *
 * <p>Contém dados pessoais de criança: só o responsável e os analistas de creche a enxergam, e a consulta
 * pública por protocolo devolve apenas situação e posição. A posição na fila não é auditada pelo Envers,
 * porque muda a cada reclassificação e geraria uma versão por dia sem decisão de ninguém.
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Audited
@Entity
@Table(name = "inscricao")
public class Inscricao {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Identificador público, não sequencial, para consulta sem login. */
    @Column(nullable = false, unique = true, length = 20)
    private String protocolo;

    @Audited(targetAuditMode = RelationTargetAuditMode.NOT_AUDITED)
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "unidade_id", nullable = false)
    private UnidadeEducacional unidade;

    @Column(nullable = false, length = 200)
    private String nomeCrianca;

    @Column(nullable = false)
    private LocalDate dataNascimento;

    @Column(nullable = false, length = 11)
    private String cpfResponsavel;

    @Column(nullable = false, length = 200)
    private String nomeResponsavel;

    @Column(nullable = false, length = 200)
    private String emailResponsavel;

    @Column(nullable = false, precision = 15, scale = 2)
    private BigDecimal rendaFamiliar;

    @Column(nullable = false)
    private Integer pessoasFamilia;

    /** Irmão já matriculado na mesma unidade. */
    @Column(nullable = false)
    private boolean irmaoNaUnidade;

    @Column(nullable = false, length = 200)
    private String documentoChave;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SituacaoInscricao situacao;

    @NotAudited
    private Integer pontuacao;

    @NotAudited
    private Integer posicao;

    @Column(length = 2000)
    private String motivoDecisao;

    @Column(nullable = false)
    private Instant inscritaEm;

    private Instant convocadaEm;

    private LocalDate prazoMatricula;

    @NotAudited
    private Instant notificadaEm;

    Inscricao(String protocolo, UnidadeEducacional unidade, String nomeCrianca, LocalDate dataNascimento,
            String cpfResponsavel, String nomeResponsavel, String emailResponsavel, BigDecimal rendaFamiliar,
            int pessoasFamilia, boolean irmaoNaUnidade, String documentoChave) {
        this.protocolo = protocolo;
        this.unidade = unidade;
        this.nomeCrianca = nomeCrianca;
        this.dataNascimento = dataNascimento;
        this.cpfResponsavel = cpfResponsavel;
        this.nomeResponsavel = nomeResponsavel;
        this.emailResponsavel = emailResponsavel;
        this.rendaFamiliar = rendaFamiliar;
        this.pessoasFamilia = pessoasFamilia;
        this.irmaoNaUnidade = irmaoNaUnidade;
        this.documentoChave = documentoChave;
        this.situacao = SituacaoInscricao.AGUARDANDO_ANALISE;
        this.inscritaEm = Instant.now();
    }

    void deferir() {
        mudarPara(SituacaoInscricao.NA_FILA);
    }

    void indeferir(String motivo) {
        if (motivo == null || motivo.isBlank()) {
            throw new RegraNegocioException("O indeferimento exige motivo");
        }
        mudarPara(SituacaoInscricao.INDEFERIDA);
        motivoDecisao = motivo;
    }

    void convocar(LocalDate prazo) {
        mudarPara(SituacaoInscricao.CONVOCADA);
        convocadaEm = Instant.now();
        prazoMatricula = prazo;
        posicao = null;
    }

    void matricular() {
        mudarPara(SituacaoInscricao.MATRICULADA);
    }

    void desistir(String motivo) {
        mudarPara(SituacaoInscricao.DESISTENTE);
        motivoDecisao = motivo;
        posicao = null;
    }

    void classificar(int pontuacao, int posicao) {
        this.pontuacao = pontuacao;
        this.posicao = posicao;
    }

    void registrarNotificacao() {
        notificadaEm = Instant.now();
    }

    private void mudarPara(SituacaoInscricao destino) {
        situacao.validarTransicao(destino);
        situacao = destino;
    }
}

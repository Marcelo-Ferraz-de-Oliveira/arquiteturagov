package br.gov.arquiteturagov.modulos.iptu.guia;

import java.time.Instant;

import br.gov.arquiteturagov.modulos.iptu.lancamento.Lancamento;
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
 * Guia de pagamento de um lançamento, registrada de forma assíncrona no banco arrecadador.
 *
 * <pre>
 * SOLICITADA ──► EMITIDA
 *     ├────────► ERRO     (recusa ou tentativas esgotadas; o cidadão pode pedir outra)
 *     └────────► INCERTA  (pode ter sido registrada; exige verificação antes de nova emissão)
 * </pre>
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "guia_pagamento")
public class GuiaPagamento {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "lancamento_id", nullable = false)
    private Lancamento lancamento;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Situacao situacao;

    @Column(length = 100)
    private String identificadorExterno;

    @Column(length = 60)
    private String codigoBarras;

    @Column(length = 80)
    private String linhaDigitavel;

    @Column(length = 1000)
    private String erro;

    @Column(nullable = false)
    private Instant solicitadaEm;

    private Instant emitidaEm;

    public GuiaPagamento(Lancamento lancamento) {
        this.lancamento = lancamento;
        this.situacao = Situacao.SOLICITADA;
        this.solicitadaEm = Instant.now();
    }

    public String nossoNumero() {
        return "IPTU-" + id;
    }

    public void registrarEmissao(String identificadorExterno, String codigoBarras, String linhaDigitavel) {
        exigirSolicitada();
        this.situacao = Situacao.EMITIDA;
        this.identificadorExterno = identificadorExterno;
        this.codigoBarras = codigoBarras;
        this.linhaDigitavel = linhaDigitavel;
        this.emitidaEm = Instant.now();
    }

    public void registrarErro(String erro) {
        exigirSolicitada();
        this.situacao = Situacao.ERRO;
        this.erro = erro;
    }

    public void registrarIncerteza(String erro) {
        exigirSolicitada();
        this.situacao = Situacao.INCERTA;
        this.erro = erro;
    }

    private void exigirSolicitada() {
        if (situacao != Situacao.SOLICITADA) {
            throw new RegraNegocioException("Guia " + id + " não está aguardando emissão");
        }
    }

    public enum Situacao {
        SOLICITADA,
        EMITIDA,
        ERRO,
        INCERTA;

        /** Situações que impedem pedir outra guia para o mesmo lançamento. */
        public boolean bloqueiaNovaSolicitacao() {
            return this != ERRO;
        }
    }
}

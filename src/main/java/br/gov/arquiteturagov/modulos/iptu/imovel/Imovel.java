package br.gov.arquiteturagov.modulos.iptu.imovel;

import java.math.BigDecimal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Imóvel do cadastro imobiliário municipal. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "imovel")
public class Imovel {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Inscrição imobiliária, identificador público do imóvel. */
    @Column(nullable = false, unique = true, length = 30)
    private String inscricao;

    @Column(nullable = false, length = 300)
    private String endereco;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Finalidade finalidade;

    @Column(nullable = false, precision = 15, scale = 2)
    private BigDecimal valorVenal;

    @Column(nullable = false, length = 11)
    private String cpfProprietario;

    @Column(nullable = false, length = 200)
    private String nomeProprietario;

    public enum Finalidade {
        RESIDENCIAL,
        NAO_RESIDENCIAL
    }
}

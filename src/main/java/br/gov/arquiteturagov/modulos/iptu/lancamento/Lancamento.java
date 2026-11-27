package br.gov.arquiteturagov.modulos.iptu.lancamento;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

import br.gov.arquiteturagov.modulos.iptu.imovel.Imovel;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** IPTU de um imóvel em um exercício. Guarda os valores usados no cálculo para não depender de alterações futuras. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "lancamento", uniqueConstraints = @UniqueConstraint(columnNames = { "imovel_id", "exercicio" }))
public class Lancamento {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "imovel_id", nullable = false)
    private Imovel imovel;

    @Column(nullable = false)
    private Integer exercicio;

    @Column(nullable = false, precision = 15, scale = 2)
    private BigDecimal valorVenal;

    @Column(nullable = false, precision = 7, scale = 6)
    private BigDecimal aliquota;

    @Column(nullable = false, precision = 15, scale = 2)
    private BigDecimal valor;

    @Column(nullable = false)
    private LocalDate vencimento;

    /** Verdadeiro quando um pedido de isenção foi deferido. */
    @Column(nullable = false)
    private boolean isento;

    @Column(nullable = false)
    private Instant lancadoEm;
}

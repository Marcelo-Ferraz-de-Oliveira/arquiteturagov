package br.gov.arquiteturagov.modulos.iptu.lancamento;

import java.math.BigDecimal;

import br.gov.arquiteturagov.modulos.iptu.imovel.Imovel;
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

/**
 * Alíquota por exercício, finalidade e faixa de valor venal.
 *
 * <p>Parâmetro que muda por lei municipal: fica em tabela, com vigência por exercício, e não no código.
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "faixa_aliquota")
public class FaixaAliquota {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Integer exercicio;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Imovel.Finalidade finalidade;

    /** Limite superior da faixa; {@code null} na última faixa. */
    @Column(precision = 15, scale = 2)
    private BigDecimal valorVenalAte;

    /** Alíquota em fração (0.0100 = 1%). */
    @Column(nullable = false, precision = 7, scale = 6)
    private BigDecimal aliquota;
}

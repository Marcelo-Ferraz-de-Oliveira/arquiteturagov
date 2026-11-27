package br.gov.arquiteturagov.modulos.creche.unidade;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Creche municipal que recebe inscrições. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "unidade_educacional")
public class UnidadeEducacional {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 20)
    private String codigo;

    @Column(nullable = false, length = 200)
    private String nome;

    @Column(nullable = false, length = 300)
    private String endereco;

    /** Total de vagas de creche da unidade. */
    @Column(nullable = false)
    private Integer vagas;
}

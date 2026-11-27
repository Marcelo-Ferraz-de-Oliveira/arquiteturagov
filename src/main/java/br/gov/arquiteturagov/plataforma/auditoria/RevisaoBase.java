package br.gov.arquiteturagov.plataforma.auditoria;

import java.io.Serializable;

import org.hibernate.envers.RevisionNumber;
import org.hibernate.envers.RevisionTimestamp;

import jakarta.persistence.Column;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.MappedSuperclass;
import lombok.Getter;
import lombok.Setter;

/**
 * Revisão do Hibernate Envers com o autor da alteração.
 *
 * <p>Cada módulo declara uma entidade {@code @RevisionEntity} que estende esta classe, porque o histórico
 * precisa ficar no mesmo banco das entidades auditadas.
 */
@Getter
@Setter
@MappedSuperclass
public abstract class RevisaoBase implements Serializable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @RevisionNumber
    private Long id;

    @RevisionTimestamp
    @Column(name = "momento", nullable = false)
    private long momento;

    @Column(name = "autor", nullable = false, length = 100)
    private String autor;
}

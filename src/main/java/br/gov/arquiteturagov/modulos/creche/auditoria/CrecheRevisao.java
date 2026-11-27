package br.gov.arquiteturagov.modulos.creche.auditoria;

import org.hibernate.envers.RevisionEntity;

import br.gov.arquiteturagov.plataforma.auditoria.AutorRevisaoListener;
import br.gov.arquiteturagov.plataforma.auditoria.RevisaoBase;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/** Revisões do Envers no banco da Creche. */
@Entity
@Table(name = "revisao")
@RevisionEntity(AutorRevisaoListener.class)
public class CrecheRevisao extends RevisaoBase {
}

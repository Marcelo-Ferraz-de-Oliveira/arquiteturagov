package br.gov.arquiteturagov.plataforma.auditoria;

import org.hibernate.envers.RevisionListener;

import br.gov.arquiteturagov.plataforma.seguranca.UsuarioAtual;

/** Preenche o autor de cada revisão do Envers com o usuário da requisição, ou "sistema". */
public class AutorRevisaoListener implements RevisionListener {

    @Override
    public void newRevision(Object revisao) {
        ((RevisaoBase) revisao).setAutor(UsuarioAtual.identificacaoParaAuditoria());
    }
}

package br.gov.arquiteturagov.plataforma.erro;

/** Recurso inexistente ou não visível para o usuário. Respondido com HTTP 404. */
public class RecursoNaoEncontradoException extends RuntimeException {

    public RecursoNaoEncontradoException(String recurso, Object id) {
        super(recurso + " não encontrado: " + id);
    }
}

package br.gov.arquiteturagov.plataforma.erro;

/** Violação de uma regra de negócio. Respondida com HTTP 422. */
public class RegraNegocioException extends RuntimeException {

    public RegraNegocioException(String mensagem) {
        super(mensagem);
    }
}

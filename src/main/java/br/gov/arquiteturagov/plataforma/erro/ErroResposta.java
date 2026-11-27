package br.gov.arquiteturagov.plataforma.erro;

import java.time.Instant;
import java.util.List;

/** Formato único de erro devolvido por todos os módulos. */
public record ErroResposta(
        Instant momento,
        int status,
        String erro,
        String mensagem,
        String caminho,
        List<CampoInvalido> campos) {

    public record CampoInvalido(String campo, String mensagem) {
    }
}

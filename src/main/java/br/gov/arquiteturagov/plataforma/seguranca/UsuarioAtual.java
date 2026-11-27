package br.gov.arquiteturagov.plataforma.seguranca;

import java.util.Optional;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

/** Acesso ao usuário da requisição atual. */
@Component
public class UsuarioAtual {

    /** Identificação gravada em auditoria quando não há usuário (rotinas agendadas). */
    public static final String SISTEMA = "sistema";

    public UsuarioAutenticado obter() {
        return talvez().orElseThrow(() -> new IllegalStateException("Não há usuário autenticado"));
    }

    public Optional<UsuarioAutenticado> talvez() {
        Authentication autenticacao = SecurityContextHolder.getContext().getAuthentication();
        if (!(autenticacao instanceof JwtAuthenticationToken token)) {
            return Optional.empty();
        }
        Jwt jwt = token.getToken();
        String unidade = token.getDetails() instanceof FiltroUnidadeAtiva.UnidadeAtiva u ? u.sigla() : null;
        return Optional.of(new UsuarioAutenticado(
                jwt.getSubject(),
                jwt.getClaimAsString("name"),
                jwt.getClaimAsString("email"),
                jwt.getClaimAsString("cpf"),
                unidade));
    }

    public boolean possui(String autoridade) {
        Authentication autenticacao = SecurityContextHolder.getContext().getAuthentication();
        return autenticacao != null && autenticacao.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals(autoridade));
    }

    /** Identificação para trilhas de auditoria: id do usuário ou {@value #SISTEMA}. */
    public static String identificacaoParaAuditoria() {
        Authentication autenticacao = SecurityContextHolder.getContext().getAuthentication();
        return autenticacao instanceof JwtAuthenticationToken token ? token.getName() : SISTEMA;
    }
}

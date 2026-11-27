package br.gov.arquiteturagov.plataforma.seguranca;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.lang.NonNull;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Restringe as autoridades do usuário à unidade em que ele está atuando.
 *
 * <p>Um servidor pode ter papéis em várias unidades (por exemplo, analista de IPTU na Fazenda e analista
 * de creches na Educação). O JWT traz todos eles no claim {@code perfis}, no formato
 * {@code {"FAZENDA": ["IPTU_ANALISTA"], "EDUCACAO": ["CRECHE_ANALISTA"]}}. O cliente informa a unidade
 * ativa no cabeçalho {@value #CABECALHO}, e só os papéis dessa unidade viram autoridades (menor
 * privilégio). Sem o cabeçalho, o usuário tem apenas {@link Autoridades#CIDADAO}. Uma unidade que não
 * consta do token é recusada com 403.
 *
 * <p>Executa depois da validação do token e antes da autorização.
 */
public class FiltroUnidadeAtiva extends OncePerRequestFilter {

    public static final String CABECALHO = "X-Unidade-Ativa";
    public static final String CLAIM_PERFIS = "perfis";

    @Override
    protected void doFilterInternal(@NonNull HttpServletRequest requisicao, @NonNull HttpServletResponse resposta,
            @NonNull FilterChain cadeia) throws ServletException, IOException {
        Authentication autenticacao = SecurityContextHolder.getContext().getAuthentication();
        String unidade = requisicao.getHeader(CABECALHO);

        if (autenticacao instanceof JwtAuthenticationToken token && unidade != null && !unidade.isBlank()) {
            List<String> papeis = papeisDaUnidade(token.getToken(), unidade.trim());
            if (papeis == null) {
                resposta.sendError(HttpStatus.FORBIDDEN.value(), "Unidade não autorizada para o usuário");
                return;
            }
            Collection<GrantedAuthority> autoridades = new ArrayList<>(token.getAuthorities());
            papeis.forEach(papel -> autoridades.add(new SimpleGrantedAuthority(papel)));
            JwtAuthenticationToken comUnidade = new JwtAuthenticationToken(token.getToken(), autoridades,
                    token.getName());
            comUnidade.setDetails(new UnidadeAtiva(unidade.trim()));
            SecurityContextHolder.getContext().setAuthentication(comUnidade);
        }
        cadeia.doFilter(requisicao, resposta);
    }

    /** Papéis do usuário na unidade, ou {@code null} se a unidade não consta do token. */
    static List<String> papeisDaUnidade(Jwt jwt, String unidade) {
        Object perfis = jwt.getClaims().get(CLAIM_PERFIS);
        if (!(perfis instanceof Map<?, ?> mapa) || !mapa.containsKey(unidade)) {
            return null;
        }
        Object papeis = mapa.get(unidade);
        if (!(papeis instanceof Collection<?> lista)) {
            return List.of();
        }
        return lista.stream().map(String::valueOf).toList();
    }

    /** Guardado em {@code Authentication.getDetails()} para consulta pelos serviços. */
    public record UnidadeAtiva(String sigla) {
    }
}

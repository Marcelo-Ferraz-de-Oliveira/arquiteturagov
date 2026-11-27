package br.gov.arquiteturagov.plataforma.seguranca;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

class FiltroUnidadeAtivaTest {

    private final FiltroUnidadeAtiva filtro = new FiltroUnidadeAtiva();

    @AfterEach
    void limpar() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void concedeSomenteOsPapeisDaUnidadeAtiva() throws Exception {
        autenticar(Map.of("FAZENDA", List.of("IPTU_ANALISTA"), "EDUCACAO", List.of("CRECHE_ANALISTA")));
        MockHttpServletRequest requisicao = new MockHttpServletRequest();
        requisicao.addHeader(FiltroUnidadeAtiva.CABECALHO, "FAZENDA");

        filtro.doFilter(requisicao, new MockHttpServletResponse(), new MockFilterChain());

        assertThat(autoridades()).containsExactlyInAnyOrder("CIDADAO", "IPTU_ANALISTA");
    }

    @Test
    void semCabecalhoMantemApenasCidadao() throws Exception {
        autenticar(Map.of("FAZENDA", List.of("IPTU_ANALISTA")));
        filtro.doFilter(new MockHttpServletRequest(), new MockHttpServletResponse(), new MockFilterChain());
        assertThat(autoridades()).containsExactly("CIDADAO");
    }

    @Test
    void unidadeForaDoTokenERecusada() throws Exception {
        autenticar(Map.of("FAZENDA", List.of("IPTU_ANALISTA")));
        MockHttpServletRequest requisicao = new MockHttpServletRequest();
        requisicao.addHeader(FiltroUnidadeAtiva.CABECALHO, "SAUDE");
        MockHttpServletResponse resposta = new MockHttpServletResponse();
        MockFilterChain cadeia = new MockFilterChain();

        filtro.doFilter(requisicao, resposta, cadeia);

        assertThat(resposta.getStatus()).isEqualTo(403);
        assertThat(cadeia.getRequest()).isNull();
    }

    private static void autenticar(Map<String, ?> perfis) {
        Jwt jwt = Jwt.withTokenValue("t").header("alg", "none").subject("u").claim("perfis", perfis)
                .issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(60)).build();
        List<GrantedAuthority> base = List.of(new SimpleGrantedAuthority("CIDADAO"));
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt, base, "u"));
    }

    private static List<String> autoridades() {
        return SecurityContextHolder.getContext().getAuthentication().getAuthorities().stream()
                .map(GrantedAuthority::getAuthority).toList();
    }
}

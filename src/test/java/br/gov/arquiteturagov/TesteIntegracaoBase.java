package br.gov.arquiteturagov;

import static org.mockito.Mockito.when;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.time.Instant;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.testcontainers.containers.PostgreSQLContainer;

import br.gov.arquiteturagov.plataforma.documento.ArmazenamentoDocumentos;
import br.gov.arquiteturagov.plataforma.seguranca.FiltroUnidadeAtiva;
import tools.jackson.databind.json.JsonMapper;

/**
 * Base dos testes de integração: um PostgreSQL real em contêiner com um banco por módulo ({@code iptu} e
 * {@code creche}), migrados pelo Liquibase e validados pelo Hibernate como em produção.
 *
 * <p>O provedor de identidade, o armazenamento de objetos e o servidor de e-mail são substituídos por
 * dublês. Cada usuário de teste é um token cujo conteúdo é devolvido pelo {@link JwtDecoder} simulado.
 */
@SpringBootTest(properties = { "app.agendamentos.habilitados=false", "management.health.mail.enabled=false" })
@AutoConfigureMockMvc
public abstract class TesteIntegracaoBase {

    protected static final String UNIDADE_FAZENDA = "FAZENDA";
    protected static final String UNIDADE_EDUCACAO = "EDUCACAO";

    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("iptu");

    static {
        POSTGRES.start();
        try (Connection conexao = DriverManager.getConnection(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(),
                POSTGRES.getPassword()); Statement comando = conexao.createStatement()) {
            comando.execute("CREATE DATABASE creche");
        } catch (Exception e) {
            throw new IllegalStateException("Falha ao criar o banco creche", e);
        }
    }

    @DynamicPropertySource
    static void bancos(DynamicPropertyRegistry registro) {
        String urlIptu = POSTGRES.getJdbcUrl();
        registro.add("app.bancos.iptu.url", () -> urlIptu);
        registro.add("app.bancos.iptu.usuario", POSTGRES::getUsername);
        registro.add("app.bancos.iptu.senha", POSTGRES::getPassword);
        registro.add("app.bancos.creche.url", () -> urlIptu.replace("/iptu", "/creche"));
        registro.add("app.bancos.creche.usuario", POSTGRES::getUsername);
        registro.add("app.bancos.creche.senha", POSTGRES::getPassword);
    }

    @Autowired
    protected MockMvc mvc;

    @Autowired
    protected JsonMapper json;

    @MockitoBean
    protected JwtDecoder jwtDecoder;

    @MockitoBean
    protected ArmazenamentoDocumentos armazenamento;

    @MockitoBean
    protected JavaMailSender email;

    /** Registra um usuário de teste e devolve o token que o representa. */
    protected String usuario(String id, String nome, String cpf, Map<String, ?> perfis) {
        String token = "token-" + id;
        Jwt jwt = Jwt.withTokenValue(token)
                .header("alg", "none")
                .subject(id)
                .claim("name", nome)
                .claim("email", id + "@exemplo.gov.br")
                .claim("cpf", cpf)
                .claim(FiltroUnidadeAtiva.CLAIM_PERFIS, perfis)
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(3600))
                .build();
        when(jwtDecoder.decode(token)).thenReturn(jwt);
        return token;
    }

    protected static MockHttpServletRequestBuilder como(MockHttpServletRequestBuilder requisicao, String token) {
        return requisicao.header("Authorization", "Bearer " + token);
    }

    protected static MockHttpServletRequestBuilder como(MockHttpServletRequestBuilder requisicao, String token,
            String unidade) {
        return como(requisicao, token).header(FiltroUnidadeAtiva.CABECALHO, unidade);
    }

    protected String corpo(Object objeto) {
        return json.writeValueAsString(objeto);
    }
}

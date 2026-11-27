package br.gov.arquiteturagov.plataforma.seguranca;

import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

/**
 * API sem estado de sessão que atua como servidor de recursos OAuth2.
 *
 * <p>O JWT é validado localmente com as chaves públicas do emissor configurado em
 * {@code spring.security.oauth2.resourceserver.jwt.issuer-uri}, verificando assinatura, emissor e
 * audiência. Qualquer provedor OpenID Connect serve (por exemplo, Keycloak). Rotas públicas ficam todas
 * sob {@code /api/v1/public/**}.
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SegurancaConfig {

    @Bean
    SecurityFilterChain cadeiaSeguranca(HttpSecurity http) throws Exception {
        http
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .csrf(csrf -> csrf.disable())
                .cors(Customizer.withDefaults())
                .authorizeHttpRequests(rotas -> rotas
                        .requestMatchers(
                                "/api/v1/public/**",
                                "/actuator/health/**",
                                "/actuator/prometheus",
                                "/swagger-ui/**",
                                "/swagger-ui.html",
                                "/v3/api-docs/**")
                        .permitAll()
                        .anyRequest().authenticated())
                .oauth2ResourceServer(oauth2 -> oauth2.jwt(jwt -> jwt.jwtAuthenticationConverter(conversorJwt())))
                .addFilterAfter(new FiltroUnidadeAtiva(), BearerTokenAuthenticationFilter.class);
        return http.build();
    }

    /** Todo usuário autenticado é {@link Autoridades#CIDADAO}; papéis de unidade vêm do {@link FiltroUnidadeAtiva}. */
    private static JwtAuthenticationConverter conversorJwt() {
        JwtAuthenticationConverter conversor = new JwtAuthenticationConverter();
        conversor.setJwtGrantedAuthoritiesConverter(jwt -> List.of(new SimpleGrantedAuthority(Autoridades.CIDADAO)));
        return conversor;
    }

    @Bean
    CorsConfigurationSource corsConfigurationSource(PropriedadesCors propriedades) {
        CorsConfiguration configuracao = new CorsConfiguration();
        configuracao.setAllowedOriginPatterns(propriedades.origensPermitidas());
        configuracao.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
        configuracao.setAllowedHeaders(List.of("*"));
        configuracao.setAllowCredentials(true);
        UrlBasedCorsConfigurationSource fonte = new UrlBasedCorsConfigurationSource();
        fonte.registerCorsConfiguration("/**", configuracao);
        return fonte;
    }

    @ConfigurationProperties("app.cors")
    public record PropriedadesCors(List<String> origensPermitidas) {
        public PropriedadesCors {
            origensPermitidas = origensPermitidas == null ? List.of() : origensPermitidas;
        }
    }
}

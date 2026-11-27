package br.gov.arquiteturagov;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.data.web.config.EnableSpringDataWebSupport;

import static org.springframework.data.web.config.EnableSpringDataWebSupport.PageSerializationMode.VIA_DTO;

/**
 * API modular de referência para sistemas administrativos de órgãos públicos.
 *
 * <p>Um único artefato executável reúne a infraestrutura comum ({@code plataforma}) e os módulos de
 * negócio ({@code modulos}). Cada módulo tem pacote, prefixo de rota, banco de dados e gerenciador de
 * transações próprios.
 */
@SpringBootApplication
@ConfigurationPropertiesScan
@EnableSpringDataWebSupport(pageSerializationMode = VIA_DTO)
public class ArquiteturaGovApplication {

    public static void main(String[] args) {
        SpringApplication.run(ArquiteturaGovApplication.class, args);
    }
}

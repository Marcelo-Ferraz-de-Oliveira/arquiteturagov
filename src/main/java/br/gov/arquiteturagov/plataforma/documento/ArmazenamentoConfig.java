package br.gov.arquiteturagov.plataforma.documento;

import java.net.URI;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

/** Clientes do SDK S3, com endereçamento por caminho para funcionar com MinIO e similares. */
@Configuration
public class ArmazenamentoConfig {

    @Bean(destroyMethod = "close")
    S3Client clienteS3(PropriedadesArmazenamento p) {
        return S3Client.builder()
                .endpointOverride(URI.create(p.endpoint()))
                .region(Region.of(p.regiao()))
                .credentialsProvider(credenciais(p))
                .serviceConfiguration(S3Configuration.builder().pathStyleAccessEnabled(true).build())
                .build();
    }

    @Bean(destroyMethod = "close")
    S3Presigner assinadorS3(PropriedadesArmazenamento p) {
        return S3Presigner.builder()
                .endpointOverride(URI.create(p.endpoint()))
                .region(Region.of(p.regiao()))
                .credentialsProvider(credenciais(p))
                .serviceConfiguration(S3Configuration.builder().pathStyleAccessEnabled(true).build())
                .build();
    }

    private static StaticCredentialsProvider credenciais(PropriedadesArmazenamento p) {
        return StaticCredentialsProvider.create(AwsBasicCredentials.create(p.chaveAcesso(), p.chaveSecreta()));
    }
}

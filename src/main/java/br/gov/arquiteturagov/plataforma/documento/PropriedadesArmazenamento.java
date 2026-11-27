package br.gov.arquiteturagov.plataforma.documento;

import java.time.Duration;
import java.util.Set;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Armazenamento de objetos compatível com S3 (por exemplo, MinIO), lido de {@code app.armazenamento}.
 *
 * @param endpoint          endereço do serviço
 * @param regiao            região (obrigatória no SDK, mesmo em MinIO)
 * @param chaveAcesso       chave de acesso
 * @param chaveSecreta      chave secreta
 * @param bucket            bucket dos documentos
 * @param validadeUrl       validade da URL pré-assinada de envio
 * @param tamanhoMaximo     tamanho máximo de cada arquivo, em bytes
 * @param tiposPermitidos   tipos de conteúdo aceitos
 */
@ConfigurationProperties("app.armazenamento")
public record PropriedadesArmazenamento(
        String endpoint,
        String regiao,
        String chaveAcesso,
        String chaveSecreta,
        String bucket,
        Duration validadeUrl,
        Long tamanhoMaximo,
        Set<String> tiposPermitidos) {

    public PropriedadesArmazenamento {
        validadeUrl = validadeUrl == null ? Duration.ofMinutes(15) : validadeUrl;
        tamanhoMaximo = tamanhoMaximo == null ? 10L * 1024 * 1024 : tamanhoMaximo;
        tiposPermitidos = tiposPermitidos == null ? Set.of("application/pdf", "image/jpeg", "image/png")
                : tiposPermitidos;
    }
}

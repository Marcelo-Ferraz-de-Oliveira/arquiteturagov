package br.gov.arquiteturagov.plataforma.documento;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import org.springframework.stereotype.Service;

import br.gov.arquiteturagov.plataforma.erro.RegraNegocioException;
import lombok.RequiredArgsConstructor;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.HeadObjectRequest;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.PutObjectPresignRequest;

/**
 * Envio de documentos sem passar pela API.
 *
 * <ol>
 * <li>O cliente pede uma URL informando nome, tipo e tamanho ({@link #gerarUrlEnvio}).</li>
 * <li>O cliente envia o arquivo com {@code PUT} diretamente ao armazenamento.</li>
 * <li>Ao salvar o pedido, o módulo chama {@link #exigirExistencia} antes de associar a chave.</li>
 * </ol>
 *
 * <p>A API não consome memória nem banda com os arquivos e continua decidindo quem pode enviar.
 */
@Service
@RequiredArgsConstructor
public class ArmazenamentoDocumentos {

    private static final String PREFIXO = "documentos/";
    private static final Map<String, String> EXTENSOES = Map.of(
            "application/pdf", ".pdf", "image/jpeg", ".jpg", "image/png", ".png");

    private final S3Client clienteS3;
    private final S3Presigner assinador;
    private final PropriedadesArmazenamento propriedades;

    public UrlEnvio gerarUrlEnvio(String tipoConteudo, long tamanho) {
        if (!propriedades.tiposPermitidos().contains(tipoConteudo)) {
            throw new RegraNegocioException("Tipo de arquivo não permitido: " + tipoConteudo);
        }
        if (tamanho <= 0 || tamanho > propriedades.tamanhoMaximo()) {
            throw new RegraNegocioException("Tamanho do arquivo deve estar entre 1 e " + propriedades.tamanhoMaximo()
                    + " bytes");
        }
        String chave = PREFIXO + UUID.randomUUID() + EXTENSOES.getOrDefault(tipoConteudo, "");
        PutObjectRequest objeto = PutObjectRequest.builder()
                .bucket(propriedades.bucket())
                .key(chave)
                .contentType(tipoConteudo)
                .contentLength(tamanho)
                .build();
        var assinado = assinador.presignPutObject(PutObjectPresignRequest.builder()
                .signatureDuration(propriedades.validadeUrl())
                .putObjectRequest(objeto)
                .build());
        return new UrlEnvio(assinado.url().toString(), chave, Instant.now().plus(propriedades.validadeUrl()));
    }

    /** Recusa chaves fora do prefixo de documentos ou que ainda não foram enviadas. */
    public void exigirExistencia(String chave) {
        if (chave == null || !chave.startsWith(PREFIXO)) {
            throw new RegraNegocioException("Chave de documento inválida");
        }
        try {
            clienteS3.headObject(HeadObjectRequest.builder().bucket(propriedades.bucket()).key(chave).build());
        } catch (NoSuchKeyException e) {
            throw new RegraNegocioException("Documento não encontrado no armazenamento: " + chave);
        }
    }

    public record UrlEnvio(String url, String chave, Instant expiraEm) {
    }
}

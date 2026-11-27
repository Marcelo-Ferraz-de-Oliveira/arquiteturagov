package br.gov.arquiteturagov.plataforma.documento;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;

@Tag(name = "Documentos")
@RestController
@RequestMapping("/api/v1/documentos")
@RequiredArgsConstructor
public class DocumentoController {

    private final ArmazenamentoDocumentos armazenamento;

    @Operation(summary = "Gera URL pré-assinada para envio direto de um documento ao armazenamento")
    @PostMapping("/url-envio")
    public ArmazenamentoDocumentos.UrlEnvio gerarUrlEnvio(@Valid @RequestBody SolicitacaoUrlEnvio solicitacao) {
        return armazenamento.gerarUrlEnvio(solicitacao.tipoConteudo(), solicitacao.tamanho());
    }

    public record SolicitacaoUrlEnvio(@NotBlank String tipoConteudo, @Positive long tamanho) {
    }
}

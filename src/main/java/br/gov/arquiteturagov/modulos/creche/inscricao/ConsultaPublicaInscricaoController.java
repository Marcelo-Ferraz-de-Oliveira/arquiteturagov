package br.gov.arquiteturagov.modulos.creche.inscricao;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

/** Rota pública (sem login), sob o prefixo único {@code /api/v1/public}. Não devolve dados pessoais. */
@Tag(name = "Creche - Consulta pública")
@RestController
@RequestMapping("/api/v1/public/creche")
@RequiredArgsConstructor
public class ConsultaPublicaInscricaoController {

    private final InscricaoService servico;

    @Operation(summary = "Situação e posição na fila pelo protocolo")
    @SecurityRequirements
    @GetMapping("/inscricoes/{protocolo}")
    public InscricaoDtos.ConsultaPublica consultar(@PathVariable String protocolo) {
        return servico.consultarPorProtocolo(protocolo);
    }
}

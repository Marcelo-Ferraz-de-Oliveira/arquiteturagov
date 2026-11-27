package br.gov.arquiteturagov.modulos.iptu.guia;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

@Tag(name = "IPTU - Guias de pagamento")
@RestController
@RequestMapping("/api/v1/iptu")
@RequiredArgsConstructor
public class GuiaController {

    private final GuiaService servico;

    @Operation(summary = "Solicita a guia de pagamento; a emissão é assíncrona (acompanhe pela situação)")
    @PostMapping("/lancamentos/{lancamentoId}/guias")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public GuiaService.GuiaResposta solicitar(@PathVariable Long lancamentoId) {
        return servico.solicitar(lancamentoId);
    }

    @GetMapping("/guias/{id}")
    public GuiaService.GuiaResposta obter(@PathVariable Long id) {
        return servico.obter(id);
    }
}

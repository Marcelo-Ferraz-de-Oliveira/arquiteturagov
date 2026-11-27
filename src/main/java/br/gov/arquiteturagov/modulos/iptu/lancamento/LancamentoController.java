package br.gov.arquiteturagov.modulos.iptu.lancamento;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

@Tag(name = "IPTU - Lançamentos")
@RestController
@RequestMapping("/api/v1/iptu/lancamentos")
@RequiredArgsConstructor
public class LancamentoController {

    private final LancamentoService servico;

    @Operation(summary = "Lança o IPTU do exercício para todos os imóveis ainda não lançados")
    @PostMapping("/exercicios/{exercicio}")
    @PreAuthorize("hasAuthority('IPTU_ANALISTA')")
    public Map<String, Integer> lancarExercicio(@PathVariable int exercicio,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate vencimento) {
        return Map.of("lancamentosCriados", servico.lancarExercicio(exercicio, vencimento));
    }

    @Operation(summary = "Lançamentos dos imóveis do cidadão no exercício")
    @GetMapping("/meus")
    public List<LancamentoService.LancamentoResposta> listarMeus(@RequestParam int exercicio) {
        return servico.listarMeus(exercicio);
    }

    @GetMapping("/{id}")
    public LancamentoService.LancamentoResposta obter(@PathVariable Long id) {
        return LancamentoService.LancamentoResposta.de(servico.obterVisivel(id));
    }
}

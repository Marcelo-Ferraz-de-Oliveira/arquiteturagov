package br.gov.arquiteturagov.modulos.iptu.imovel;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@Tag(name = "IPTU - Imóveis")
@RestController
@RequestMapping("/api/v1/iptu/imoveis")
@RequiredArgsConstructor
public class ImovelController {

    private final ImovelService servico;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('IPTU_ANALISTA')")
    public ImovelDtos.Resposta cadastrar(@Valid @RequestBody ImovelDtos.Criacao dados) {
        return servico.cadastrar(dados);
    }

    @GetMapping
    @PreAuthorize("hasAuthority('IPTU_ANALISTA')")
    public Page<ImovelDtos.Resposta> listar(@RequestParam(required = false) String inscricao, Pageable paginacao) {
        return servico.listar(inscricao, paginacao);
    }

    @GetMapping("/meus")
    public List<ImovelDtos.Resposta> listarMeus() {
        return servico.listarMeus();
    }
}

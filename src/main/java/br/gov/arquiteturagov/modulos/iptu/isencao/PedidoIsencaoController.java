package br.gov.arquiteturagov.modulos.iptu.isencao;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import br.gov.arquiteturagov.plataforma.auditoria.RegistroAcoes;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@Tag(name = "IPTU - Isenções")
@RestController
@RequestMapping("/api/v1/iptu/isencoes")
@RequiredArgsConstructor
public class PedidoIsencaoController {

    private final PedidoIsencaoService servico;

    @Operation(summary = "Abre pedido de isenção para um lançamento do cidadão")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PedidoIsencaoDtos.Resposta abrir(@Valid @RequestBody PedidoIsencaoDtos.Abertura dados) {
        return servico.abrir(dados);
    }

    @GetMapping
    @PreAuthorize("hasAuthority('IPTU_ANALISTA')")
    public Page<PedidoIsencaoDtos.Resposta> listar(@RequestParam(required = false) SituacaoPedidoIsencao situacao,
            @RequestParam(required = false) Integer exercicio, @RequestParam(required = false) String inscricao,
            Pageable paginacao) {
        return servico.listar(situacao, exercicio, inscricao, paginacao);
    }

    @GetMapping("/meus")
    public List<PedidoIsencaoDtos.Resposta> listarMeus() {
        return servico.listarMeus();
    }

    @GetMapping("/{id}")
    public PedidoIsencaoDtos.Resposta obter(@PathVariable Long id) {
        return servico.obter(id);
    }

    @PostMapping("/{id}/deferimento")
    @PreAuthorize("hasAuthority('IPTU_ANALISTA')")
    public PedidoIsencaoDtos.Resposta deferir(@PathVariable Long id,
            @Valid @RequestBody PedidoIsencaoDtos.Decisao decisao) {
        return servico.deferir(id, decisao.fundamento());
    }

    @PostMapping("/{id}/indeferimento")
    @PreAuthorize("hasAuthority('IPTU_ANALISTA')")
    public PedidoIsencaoDtos.Resposta indeferir(@PathVariable Long id,
            @Valid @RequestBody PedidoIsencaoDtos.Decisao decisao) {
        return servico.indeferir(id, decisao.fundamento());
    }

    @PostMapping("/{id}/cancelamento")
    public PedidoIsencaoDtos.Resposta cancelar(@PathVariable Long id) {
        return servico.cancelar(id);
    }

    @Operation(summary = "Trilha de ações de negócio do pedido")
    @GetMapping("/{id}/acoes")
    public List<RegistroAcoes.Acao> acoes(@PathVariable Long id) {
        return servico.acoes(id);
    }

    @Operation(summary = "Versões do pedido registradas pelo Envers")
    @GetMapping("/{id}/versoes")
    @PreAuthorize("hasAuthority('IPTU_ANALISTA')")
    public List<PedidoIsencaoDtos.Versao> versoes(@PathVariable Long id) {
        return servico.versoes(id);
    }
}

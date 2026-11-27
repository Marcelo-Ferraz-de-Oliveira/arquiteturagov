package br.gov.arquiteturagov.modulos.creche.inscricao;

import java.util.List;
import java.util.Map;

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

@Tag(name = "Creche - Inscrições")
@RestController
@RequestMapping("/api/v1/creche")
@RequiredArgsConstructor
public class InscricaoController {

    private final InscricaoService servico;
    private final FilaEsperaService filaEspera;

    @Operation(summary = "Inscreve uma criança na fila de espera de uma unidade")
    @PostMapping("/inscricoes")
    @ResponseStatus(HttpStatus.CREATED)
    public InscricaoDtos.Resposta inscrever(@Valid @RequestBody InscricaoDtos.Criacao dados) {
        return servico.inscrever(dados);
    }

    @GetMapping("/inscricoes")
    @PreAuthorize("hasAuthority('CRECHE_ANALISTA')")
    public Page<InscricaoDtos.Resposta> listar(@RequestParam(required = false) Long unidadeId,
            @RequestParam(required = false) SituacaoInscricao situacao,
            @RequestParam(required = false) String protocolo, Pageable paginacao) {
        return servico.listar(unidadeId, situacao, protocolo, paginacao);
    }

    @GetMapping("/inscricoes/minhas")
    public List<InscricaoDtos.Resposta> listarMinhas() {
        return servico.listarMinhas();
    }

    @GetMapping("/inscricoes/{id}")
    public InscricaoDtos.Resposta obter(@PathVariable Long id) {
        return servico.obter(id);
    }

    @PostMapping("/inscricoes/{id}/deferimento")
    @PreAuthorize("hasAuthority('CRECHE_ANALISTA')")
    public InscricaoDtos.Resposta deferir(@PathVariable Long id) {
        return servico.deferir(id);
    }

    @PostMapping("/inscricoes/{id}/indeferimento")
    @PreAuthorize("hasAuthority('CRECHE_ANALISTA')")
    public InscricaoDtos.Resposta indeferir(@PathVariable Long id, @Valid @RequestBody InscricaoDtos.Motivo motivo) {
        return servico.indeferir(id, motivo.motivo());
    }

    @PostMapping("/inscricoes/{id}/matricula")
    @PreAuthorize("hasAuthority('CRECHE_ANALISTA')")
    public InscricaoDtos.Resposta matricular(@PathVariable Long id) {
        return servico.matricular(id);
    }

    @PostMapping("/inscricoes/{id}/desistencia")
    public InscricaoDtos.Resposta desistir(@PathVariable Long id, @Valid @RequestBody InscricaoDtos.Motivo motivo) {
        return servico.desistir(id, motivo.motivo());
    }

    @GetMapping("/inscricoes/{id}/acoes")
    public List<RegistroAcoes.Acao> acoes(@PathVariable Long id) {
        return servico.acoes(id);
    }

    @Operation(summary = "Convoca as próximas inscrições da fila da unidade, até o limite de vagas livres")
    @PostMapping("/unidades/{unidadeId}/convocacoes")
    @PreAuthorize("hasAuthority('CRECHE_ANALISTA')")
    public Map<String, Integer> convocar(@PathVariable Long unidadeId,
            @Valid @RequestBody InscricaoDtos.Convocacao convocacao) {
        return Map.of("convocadas", filaEspera.convocar(unidadeId, convocacao.quantidade()));
    }
}

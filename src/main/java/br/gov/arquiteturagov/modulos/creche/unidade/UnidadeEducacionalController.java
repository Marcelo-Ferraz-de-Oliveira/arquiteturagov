package br.gov.arquiteturagov.modulos.creche.unidade;

import java.util.List;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import br.gov.arquiteturagov.modulos.creche.configuracao.CrecheBanco;
import br.gov.arquiteturagov.plataforma.auditoria.RegistroAcoes;
import br.gov.arquiteturagov.plataforma.erro.RegraNegocioException;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/**
 * Cadastro de unidades. Exemplo de funcionalidade simples, sem regras próprias: o controlador usa o
 * repositório diretamente, sem camada de serviço.
 */
@Tag(name = "Creche - Unidades")
@RestController
@RequestMapping("/api/v1/creche/unidades")
public class UnidadeEducacionalController {

    private final UnidadeEducacionalRepository unidades;
    private final RegistroAcoes acoes;

    public UnidadeEducacionalController(UnidadeEducacionalRepository unidades,
            @Qualifier("crecheRegistroAcoes") RegistroAcoes acoes) {
        this.unidades = unidades;
        this.acoes = acoes;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('CRECHE_ANALISTA')")
    @Transactional(CrecheBanco.TRANSACOES)
    public Resposta cadastrar(@Valid @RequestBody Criacao dados) {
        if (unidades.existsByCodigo(dados.codigo())) {
            throw new RegraNegocioException("Código de unidade já cadastrado: " + dados.codigo());
        }
        UnidadeEducacional unidade = new UnidadeEducacional();
        unidade.setCodigo(dados.codigo());
        unidade.setNome(dados.nome());
        unidade.setEndereco(dados.endereco());
        unidade.setVagas(dados.vagas());
        unidade = unidades.save(unidade);
        acoes.registrar("CADASTRO_UNIDADE", "unidade_educacional", unidade.getId(),
                "Unidade " + unidade.getNome() + " cadastrada", null);
        return Resposta.de(unidade);
    }

    @GetMapping
    @Transactional(value = CrecheBanco.TRANSACOES, readOnly = true)
    public List<Resposta> listar() {
        return unidades.findAllByOrderByNome().stream().map(Resposta::de).toList();
    }

    public record Criacao(@NotBlank @Size(max = 20) String codigo, @NotBlank @Size(max = 200) String nome,
            @NotBlank @Size(max = 300) String endereco, @NotNull @Positive Integer vagas) {
    }

    public record Resposta(Long id, String codigo, String nome, String endereco, Integer vagas) {
        static Resposta de(UnidadeEducacional u) {
            return new Resposta(u.getId(), u.getCodigo(), u.getNome(), u.getEndereco(), u.getVagas());
        }
    }
}

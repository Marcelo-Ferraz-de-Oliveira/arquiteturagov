package br.gov.arquiteturagov.modulos.creche.inscricao;

import java.util.ArrayList;
import java.util.List;

import org.springframework.data.jpa.domain.Specification;

/** Filtros dinâmicos da listagem de inscrições. Filtros nulos são ignorados. */
public final class InscricaoSpecs {

    private InscricaoSpecs() {
    }

    public static Specification<Inscricao> filtros(Long unidadeId, SituacaoInscricao situacao, String protocolo) {
        List<Specification<Inscricao>> filtros = new ArrayList<>();
        if (unidadeId != null) {
            filtros.add((raiz, consulta, cb) -> cb.equal(raiz.get("unidade").get("id"), unidadeId));
        }
        if (situacao != null) {
            filtros.add((raiz, consulta, cb) -> cb.equal(raiz.get("situacao"), situacao));
        }
        if (protocolo != null && !protocolo.isBlank()) {
            filtros.add((raiz, consulta, cb) -> cb.equal(raiz.get("protocolo"), protocolo.trim().toUpperCase()));
        }
        return Specification.allOf(filtros);
    }
}

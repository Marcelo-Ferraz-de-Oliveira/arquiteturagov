package br.gov.arquiteturagov.modulos.iptu.isencao;

import java.util.ArrayList;
import java.util.List;

import org.springframework.data.jpa.domain.Specification;

/** Filtros dinâmicos da listagem de pedidos de isenção. Filtros nulos são ignorados. */
public final class PedidoIsencaoSpecs {

    private PedidoIsencaoSpecs() {
    }

    public static Specification<PedidoIsencao> filtros(SituacaoPedidoIsencao situacao, Integer exercicio,
            String inscricao) {
        List<Specification<PedidoIsencao>> filtros = new ArrayList<>();
        if (situacao != null) {
            filtros.add((raiz, consulta, cb) -> cb.equal(raiz.get("situacao"), situacao));
        }
        if (exercicio != null) {
            filtros.add((raiz, consulta, cb) -> cb.equal(raiz.get("lancamento").get("exercicio"), exercicio));
        }
        if (inscricao != null && !inscricao.isBlank()) {
            filtros.add((raiz, consulta, cb) -> cb.like(raiz.get("lancamento").get("imovel").get("inscricao"),
                    "%" + inscricao + "%"));
        }
        return Specification.allOf(filtros);
    }
}

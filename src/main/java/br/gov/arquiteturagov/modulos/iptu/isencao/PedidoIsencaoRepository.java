package br.gov.arquiteturagov.modulos.iptu.isencao;

import java.util.List;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface PedidoIsencaoRepository extends JpaRepository<PedidoIsencao, Long>,
        JpaSpecificationExecutor<PedidoIsencao> {

    boolean existsByLancamentoIdAndSituacao(Long lancamentoId, SituacaoPedidoIsencao situacao);

    @EntityGraph(attributePaths = { "lancamento", "lancamento.imovel" })
    List<PedidoIsencao> findByCpfRequerenteOrderByAbertoEmDesc(String cpfRequerente);
}

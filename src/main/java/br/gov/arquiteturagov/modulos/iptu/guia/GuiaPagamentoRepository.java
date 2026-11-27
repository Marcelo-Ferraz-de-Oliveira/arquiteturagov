package br.gov.arquiteturagov.modulos.iptu.guia;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface GuiaPagamentoRepository extends JpaRepository<GuiaPagamento, Long> {

    List<GuiaPagamento> findByLancamentoIdOrderBySolicitadaEmDesc(Long lancamentoId);

    @EntityGraph(attributePaths = { "lancamento", "lancamento.imovel" })
    @Query("SELECT g FROM GuiaPagamento g WHERE g.id = :id")
    Optional<GuiaPagamento> buscarCompleta(Long id);
}

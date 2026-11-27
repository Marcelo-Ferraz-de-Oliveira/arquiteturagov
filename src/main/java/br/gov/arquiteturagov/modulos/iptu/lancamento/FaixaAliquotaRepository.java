package br.gov.arquiteturagov.modulos.iptu.lancamento;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface FaixaAliquotaRepository extends JpaRepository<FaixaAliquota, Long> {

    List<FaixaAliquota> findByExercicio(Integer exercicio);
}

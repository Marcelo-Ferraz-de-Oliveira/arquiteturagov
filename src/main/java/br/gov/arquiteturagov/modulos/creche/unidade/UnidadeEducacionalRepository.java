package br.gov.arquiteturagov.modulos.creche.unidade;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface UnidadeEducacionalRepository extends JpaRepository<UnidadeEducacional, Long> {

    boolean existsByCodigo(String codigo);

    List<UnidadeEducacional> findAllByOrderByNome();
}

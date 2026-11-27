package br.gov.arquiteturagov.modulos.iptu.lancamento;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import br.gov.arquiteturagov.modulos.iptu.imovel.Imovel;

public interface LancamentoRepository extends JpaRepository<Lancamento, Long> {

    boolean existsByImovelAndExercicio(Imovel imovel, Integer exercicio);

    @EntityGraph(attributePaths = "imovel")
    List<Lancamento> findByImovelCpfProprietarioAndExercicioOrderByImovelInscricao(String cpf, Integer exercicio);

    @EntityGraph(attributePaths = "imovel")
    @Query("SELECT l FROM Lancamento l WHERE l.id = :id")
    Optional<Lancamento> buscarComImovel(Long id);
}

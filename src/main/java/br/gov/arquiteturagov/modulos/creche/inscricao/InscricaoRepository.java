package br.gov.arquiteturagov.modulos.creche.inscricao;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface InscricaoRepository extends JpaRepository<Inscricao, Long>, JpaSpecificationExecutor<Inscricao> {

    boolean existsByCpfResponsavelAndNomeCriancaIgnoreCaseAndDataNascimentoAndSituacaoIn(String cpf, String nome,
            LocalDate dataNascimento, Collection<SituacaoInscricao> situacoes);

    @EntityGraph(attributePaths = "unidade")
    List<Inscricao> findByCpfResponsavelOrderByInscritaEmDesc(String cpf);

    @EntityGraph(attributePaths = "unidade")
    Optional<Inscricao> findByProtocolo(String protocolo);

    List<Inscricao> findByUnidadeIdAndSituacao(Long unidadeId, SituacaoInscricao situacao);

    List<Inscricao> findByUnidadeIdAndSituacaoOrderByPosicao(Long unidadeId, SituacaoInscricao situacao);

    long countByUnidadeIdAndSituacaoIn(Long unidadeId, Collection<SituacaoInscricao> situacoes);

    List<Inscricao> findBySituacaoAndPrazoMatriculaBefore(SituacaoInscricao situacao, LocalDate data);
}

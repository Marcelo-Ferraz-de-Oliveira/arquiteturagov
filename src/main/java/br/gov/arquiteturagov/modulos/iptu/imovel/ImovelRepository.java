package br.gov.arquiteturagov.modulos.iptu.imovel;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ImovelRepository extends JpaRepository<Imovel, Long> {

    boolean existsByInscricao(String inscricao);

    List<Imovel> findByCpfProprietarioOrderByInscricao(String cpfProprietario);

    Page<Imovel> findByInscricaoContaining(String inscricao, Pageable paginacao);
}

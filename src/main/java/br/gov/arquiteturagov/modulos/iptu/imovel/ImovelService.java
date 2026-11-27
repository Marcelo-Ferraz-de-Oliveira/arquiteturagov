package br.gov.arquiteturagov.modulos.iptu.imovel;

import java.util.List;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.gov.arquiteturagov.modulos.iptu.configuracao.IptuBanco;
import br.gov.arquiteturagov.plataforma.auditoria.RegistroAcoes;
import br.gov.arquiteturagov.plataforma.erro.RegraNegocioException;
import br.gov.arquiteturagov.plataforma.seguranca.UsuarioAtual;

@Service
public class ImovelService {

    private final ImovelRepository imoveis;
    private final RegistroAcoes acoes;
    private final UsuarioAtual usuario;

    public ImovelService(ImovelRepository imoveis, @Qualifier("iptuRegistroAcoes") RegistroAcoes acoes,
            UsuarioAtual usuario) {
        this.imoveis = imoveis;
        this.acoes = acoes;
        this.usuario = usuario;
    }

    @Transactional(IptuBanco.TRANSACOES)
    public ImovelDtos.Resposta cadastrar(ImovelDtos.Criacao dados) {
        if (imoveis.existsByInscricao(dados.inscricao())) {
            throw new RegraNegocioException("Inscrição imobiliária já cadastrada: " + dados.inscricao());
        }
        Imovel imovel = new Imovel();
        imovel.setInscricao(dados.inscricao());
        imovel.setEndereco(dados.endereco());
        imovel.setFinalidade(dados.finalidade());
        imovel.setValorVenal(dados.valorVenal());
        imovel.setCpfProprietario(dados.cpfProprietario());
        imovel.setNomeProprietario(dados.nomeProprietario());
        imovel = imoveis.save(imovel);
        acoes.registrar("CADASTRO_IMOVEL", "imovel", imovel.getId(), "Imóvel " + imovel.getInscricao() + " cadastrado",
                null);
        return ImovelDtos.Resposta.de(imovel);
    }

    @Transactional(value = IptuBanco.TRANSACOES, readOnly = true)
    public Page<ImovelDtos.Resposta> listar(String inscricao, Pageable paginacao) {
        return imoveis.findByInscricaoContaining(inscricao == null ? "" : inscricao, paginacao)
                .map(ImovelDtos.Resposta::de);
    }

    @Transactional(value = IptuBanco.TRANSACOES, readOnly = true)
    public List<ImovelDtos.Resposta> listarMeus() {
        return imoveis.findByCpfProprietarioOrderByInscricao(usuario.obter().cpf()).stream()
                .map(ImovelDtos.Resposta::de)
                .toList();
    }
}

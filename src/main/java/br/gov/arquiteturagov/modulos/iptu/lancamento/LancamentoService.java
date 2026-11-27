package br.gov.arquiteturagov.modulos.iptu.lancamento;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.gov.arquiteturagov.modulos.iptu.configuracao.IptuBanco;
import br.gov.arquiteturagov.modulos.iptu.imovel.Imovel;
import br.gov.arquiteturagov.modulos.iptu.imovel.ImovelRepository;
import br.gov.arquiteturagov.plataforma.auditoria.RegistroAcoes;
import br.gov.arquiteturagov.plataforma.erro.RecursoNaoEncontradoException;
import br.gov.arquiteturagov.plataforma.erro.RegraNegocioException;
import br.gov.arquiteturagov.plataforma.seguranca.Autoridades;
import br.gov.arquiteturagov.plataforma.seguranca.UsuarioAtual;

@Service
public class LancamentoService {

    private final LancamentoRepository lancamentos;
    private final ImovelRepository imoveis;
    private final FaixaAliquotaRepository faixas;
    private final RegistroAcoes acoes;
    private final UsuarioAtual usuario;

    public LancamentoService(LancamentoRepository lancamentos, ImovelRepository imoveis, FaixaAliquotaRepository faixas,
            @Qualifier("iptuRegistroAcoes") RegistroAcoes acoes, UsuarioAtual usuario) {
        this.lancamentos = lancamentos;
        this.imoveis = imoveis;
        this.faixas = faixas;
        this.acoes = acoes;
        this.usuario = usuario;
    }

    /**
     * Lança o IPTU do exercício para todos os imóveis que ainda não o têm. Pode ser repetido: imóveis já
     * lançados são ignorados.
     *
     * @return quantidade de lançamentos criados
     */
    @Transactional(IptuBanco.TRANSACOES)
    public int lancarExercicio(int exercicio, LocalDate vencimento) {
        List<FaixaAliquota> faixasDoExercicio = faixas.findByExercicio(exercicio);
        if (faixasDoExercicio.isEmpty()) {
            throw new RegraNegocioException("Não há alíquotas cadastradas para o exercício " + exercicio);
        }
        int criados = 0;
        for (Imovel imovel : imoveis.findAll()) {
            if (lancamentos.existsByImovelAndExercicio(imovel, exercicio)) {
                continue;
            }
            List<CalculadoraIptu.Faixa> faixasDaFinalidade = faixasDoExercicio.stream()
                    .filter(f -> f.getFinalidade() == imovel.getFinalidade())
                    .map(f -> new CalculadoraIptu.Faixa(f.getValorVenalAte(), f.getAliquota()))
                    .toList();
            CalculadoraIptu.Calculo calculo = CalculadoraIptu.calcular(imovel.getValorVenal(), faixasDaFinalidade);

            Lancamento lancamento = new Lancamento();
            lancamento.setImovel(imovel);
            lancamento.setExercicio(exercicio);
            lancamento.setValorVenal(imovel.getValorVenal());
            lancamento.setAliquota(calculo.aliquota());
            lancamento.setValor(calculo.valor());
            lancamento.setVencimento(vencimento);
            lancamento.setLancadoEm(Instant.now());
            lancamentos.save(lancamento);
            criados++;
        }
        acoes.registrar("LANCAMENTO_EXERCICIO", "exercicio", exercicio,
                criados + " lançamento(s) de IPTU criados para o exercício " + exercicio, null);
        return criados;
    }

    @Transactional(value = IptuBanco.TRANSACOES, readOnly = true)
    public List<LancamentoResposta> listarMeus(int exercicio) {
        return lancamentos.findByImovelCpfProprietarioAndExercicioOrderByImovelInscricao(usuario.obter().cpf(), exercicio)
                .stream().map(LancamentoResposta::de).toList();
    }

    /** Lançamento visível ao usuário: o proprietário ou um analista de IPTU. */
    @Transactional(value = IptuBanco.TRANSACOES, readOnly = true)
    public Lancamento obterVisivel(Long id) {
        Lancamento lancamento = lancamentos.buscarComImovel(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Lançamento", id));
        boolean proprietario = lancamento.getImovel().getCpfProprietario().equals(usuario.obter().cpf());
        if (!proprietario && !usuario.possui(Autoridades.IPTU_ANALISTA)) {
            throw new RecursoNaoEncontradoException("Lançamento", id);
        }
        return lancamento;
    }

    public record LancamentoResposta(Long id, String inscricao, Integer exercicio, java.math.BigDecimal valorVenal,
            java.math.BigDecimal aliquota, java.math.BigDecimal valor, LocalDate vencimento, boolean isento) {

        public static LancamentoResposta de(Lancamento l) {
            return new LancamentoResposta(l.getId(), l.getImovel().getInscricao(), l.getExercicio(), l.getValorVenal(),
                    l.getAliquota(), l.getValor(), l.getVencimento(), l.isIsento());
        }
    }
}

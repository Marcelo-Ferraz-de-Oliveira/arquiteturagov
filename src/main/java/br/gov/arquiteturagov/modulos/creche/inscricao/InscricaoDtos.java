package br.gov.arquiteturagov.modulos.creche.inscricao;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

public final class InscricaoDtos {

    private InscricaoDtos() {
    }

    public record Criacao(
            @NotNull Long unidadeId,
            @NotBlank @Size(max = 200) String nomeCrianca,
            @NotNull @PastOrPresent LocalDate dataNascimento,
            @NotBlank @Email @Size(max = 200) String emailResponsavel,
            @NotNull @PositiveOrZero BigDecimal rendaFamiliar,
            @NotNull @Positive @Max(30) Integer pessoasFamilia,
            boolean irmaoNaUnidade,
            @NotBlank String documentoChave) {
    }

    public record Motivo(@Size(max = 2000) String motivo) {
    }

    public record Convocacao(@NotNull @Positive @Max(200) Integer quantidade) {
    }

    /** Visão completa, para o responsável e para analistas. */
    public record Resposta(Long id, String protocolo, Long unidadeId, String unidade, String nomeCrianca,
            LocalDate dataNascimento, SituacaoInscricao situacao, Integer pontuacao, Integer posicao,
            String motivoDecisao, Instant inscritaEm, LocalDate prazoMatricula) {

        public static Resposta de(Inscricao i) {
            return new Resposta(i.getId(), i.getProtocolo(), i.getUnidade().getId(), i.getUnidade().getNome(),
                    i.getNomeCrianca(), i.getDataNascimento(), i.getSituacao(), i.getPontuacao(), i.getPosicao(),
                    i.getMotivoDecisao(), i.getInscritaEm(), i.getPrazoMatricula());
        }
    }

    /** Visão pública por protocolo: sem nenhum dado pessoal. */
    public record ConsultaPublica(String protocolo, String unidade, SituacaoInscricao situacao, Integer posicao,
            LocalDate prazoMatricula) {

        public static ConsultaPublica de(Inscricao i) {
            return new ConsultaPublica(i.getProtocolo(), i.getUnidade().getNome(), i.getSituacao(), i.getPosicao(),
                    i.getPrazoMatricula());
        }
    }
}

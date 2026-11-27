package br.gov.arquiteturagov.modulos.iptu.imovel;

import java.math.BigDecimal;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/** Objetos de transferência do imóvel. */
public final class ImovelDtos {

    private ImovelDtos() {
    }

    public record Criacao(
            @NotBlank @Size(max = 30) String inscricao,
            @NotBlank @Size(max = 300) String endereco,
            @NotNull Imovel.Finalidade finalidade,
            @NotNull @Positive BigDecimal valorVenal,
            @NotBlank @Pattern(regexp = "\\d{11}") String cpfProprietario,
            @NotBlank @Size(max = 200) String nomeProprietario) {
    }

    public record Resposta(Long id, String inscricao, String endereco, Imovel.Finalidade finalidade,
            BigDecimal valorVenal, String nomeProprietario) {

        public static Resposta de(Imovel imovel) {
            return new Resposta(imovel.getId(), imovel.getInscricao(), imovel.getEndereco(), imovel.getFinalidade(),
                    imovel.getValorVenal(), imovel.getNomeProprietario());
        }
    }
}

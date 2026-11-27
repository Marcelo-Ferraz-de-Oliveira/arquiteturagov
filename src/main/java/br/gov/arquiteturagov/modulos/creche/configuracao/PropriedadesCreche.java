package br.gov.arquiteturagov.modulos.creche.configuracao;

import java.math.BigDecimal;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configurações do módulo Creche ({@code app.creche}).
 *
 * @param idadeMaximaMeses             idade máxima da criança na inscrição, em meses
 * @param rendaPerCapitaReferencia     valor de referência das faixas de renda per capita da classificação
 * @param diasParaMatricula            prazo, em dias, para efetivar a matrícula após a convocação
 * @param remetenteEmail               remetente dos e-mails de convocação
 */
@ConfigurationProperties("app.creche")
public record PropriedadesCreche(Integer idadeMaximaMeses, BigDecimal rendaPerCapitaReferencia,
        Integer diasParaMatricula, String remetenteEmail) {

    public PropriedadesCreche {
        idadeMaximaMeses = idadeMaximaMeses == null ? 47 : idadeMaximaMeses;
        rendaPerCapitaReferencia = rendaPerCapitaReferencia == null ? new BigDecimal("1500.00")
                : rendaPerCapitaReferencia;
        diasParaMatricula = diasParaMatricula == null ? 10 : diasParaMatricula;
        remetenteEmail = remetenteEmail == null ? "nao-responda@prefeitura.exemplo" : remetenteEmail;
    }
}

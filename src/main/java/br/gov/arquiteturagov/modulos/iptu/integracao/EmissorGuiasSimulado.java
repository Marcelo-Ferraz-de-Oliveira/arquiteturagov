package br.gov.arquiteturagov.modulos.iptu.integracao;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Implementação simulada, para desenvolvimento e testes. Gera códigos determinísticos a partir do nosso
 * número. A configuração impede seu uso com o perfil {@code producao}.
 */
public class EmissorGuiasSimulado implements EmissorGuiasGateway {

    @Override
    public GuiaRegistrada emitir(SolicitacaoGuia solicitacao) {
        String numero = solicitacao.nossoNumero().replaceAll("\\D", "");
        String centavos = solicitacao.valor().setScale(2, RoundingMode.HALF_EVEN).movePointRight(2)
                .max(BigDecimal.ZERO).toBigInteger().toString();
        String codigo = "8160" + pad(centavos, 11) + pad(numero, 29);
        return new GuiaRegistrada("SIMULADO-" + solicitacao.nossoNumero(), codigo, codigo.replaceAll("(.{12})", "$1 ").trim());
    }

    private static String pad(String valor, int tamanho) {
        String base = "0".repeat(tamanho) + valor;
        return base.substring(base.length() - tamanho);
    }
}

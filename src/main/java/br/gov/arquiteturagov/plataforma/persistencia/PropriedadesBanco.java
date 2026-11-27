package br.gov.arquiteturagov.plataforma.persistencia;

/**
 * Conexão de um banco de módulo, lida de {@code app.bancos.<modulo>} no {@code application.yml}.
 *
 * @param url              URL JDBC
 * @param usuario          usuário do banco
 * @param senha            senha do banco
 * @param tamanhoMaximoPool conexões simultâneas no pool
 * @param ddlAuto          {@code hibernate.hbm2ddl.auto}; padrão {@code validate}
 */
public record PropriedadesBanco(String url, String usuario, String senha, Integer tamanhoMaximoPool, String ddlAuto) {

    public PropriedadesBanco {
        tamanhoMaximoPool = tamanhoMaximoPool == null ? 10 : tamanhoMaximoPool;
        ddlAuto = ddlAuto == null ? "validate" : ddlAuto;
    }
}

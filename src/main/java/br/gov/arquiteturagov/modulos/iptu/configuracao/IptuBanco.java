package br.gov.arquiteturagov.modulos.iptu.configuracao;

/** Nomes dos componentes de persistência do módulo IPTU, usados em qualificadores e {@code @Transactional}. */
public final class IptuBanco {

    public static final String MODULO = "iptu";
    public static final String PACOTE = "br.gov.arquiteturagov.modulos.iptu";
    public static final String DATA_SOURCE = "iptuDataSource";
    public static final String LIQUIBASE = "iptuLiquibase";
    public static final String ENTITY_MANAGER_FACTORY = "iptuEntityManagerFactory";
    public static final String TRANSACOES = "iptuTransactionManager";
    public static final String TEMPLATE_TRANSACAO = "iptuTransactionTemplate";
    public static final String JDBC = "iptuJdbcTemplate";

    private IptuBanco() {
    }
}

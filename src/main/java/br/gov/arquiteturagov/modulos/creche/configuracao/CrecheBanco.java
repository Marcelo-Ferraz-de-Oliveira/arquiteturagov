package br.gov.arquiteturagov.modulos.creche.configuracao;

/** Nomes dos componentes de persistência do módulo Creche, usados em qualificadores e {@code @Transactional}. */
public final class CrecheBanco {

    public static final String MODULO = "creche";
    public static final String PACOTE = "br.gov.arquiteturagov.modulos.creche";
    public static final String DATA_SOURCE = "crecheDataSource";
    public static final String LIQUIBASE = "crecheLiquibase";
    public static final String ENTITY_MANAGER_FACTORY = "crecheEntityManagerFactory";
    public static final String TRANSACOES = "crecheTransactionManager";
    public static final String TEMPLATE_TRANSACAO = "crecheTransactionTemplate";
    public static final String JDBC = "crecheJdbcTemplate";

    private CrecheBanco() {
    }
}

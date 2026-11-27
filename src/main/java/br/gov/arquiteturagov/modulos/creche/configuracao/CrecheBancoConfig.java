package br.gov.arquiteturagov.modulos.creche.configuracao;

import java.util.List;
import java.util.concurrent.Executor;

import javax.sql.DataSource;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.DependsOn;
import org.springframework.core.env.Environment;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import br.gov.arquiteturagov.plataforma.agendamento.BloqueioAgendamento;
import br.gov.arquiteturagov.plataforma.auditoria.RegistroAcoes;
import br.gov.arquiteturagov.plataforma.fila.ConfiguracaoFila;
import br.gov.arquiteturagov.plataforma.fila.DespachanteFila;
import br.gov.arquiteturagov.plataforma.fila.FilaPersistente;
import br.gov.arquiteturagov.plataforma.fila.ProcessadorTarefa;
import br.gov.arquiteturagov.plataforma.persistencia.FabricaBancoModulo;
import br.gov.arquiteturagov.plataforma.persistencia.PropriedadesBanco;
import jakarta.persistence.EntityManagerFactory;
import liquibase.integration.spring.SpringLiquibase;
import tools.jackson.databind.json.JsonMapper;

/**
 * Banco de dados próprio do módulo Creche ({@code app.bancos.creche}).
 *
 * <p>Além das tabelas de negócio, o banco guarda a infraestrutura do módulo: trilha de ações, fila de
 * tarefas, bloqueios das rotinas agendadas e o histórico do Envers. Assim, tudo o que uma regra de
 * negócio grava participa da mesma transação.
 */
@Configuration
@EnableJpaRepositories(basePackages = CrecheBanco.PACOTE,
        entityManagerFactoryRef = CrecheBanco.ENTITY_MANAGER_FACTORY,
        transactionManagerRef = CrecheBanco.TRANSACOES)
public class CrecheBancoConfig {

    @Bean
    PropriedadesBanco crechePropriedadesBanco(Environment ambiente) {
        return Binder.get(ambiente).bind("app.bancos.creche", PropriedadesBanco.class)
                .orElseThrow(() -> new IllegalStateException("Configure app.bancos.creche"));
    }

    @Bean(CrecheBanco.DATA_SOURCE)
    DataSource crecheDataSource(@Qualifier("crechePropriedadesBanco") PropriedadesBanco propriedades) {
        return FabricaBancoModulo.dataSource(CrecheBanco.MODULO, propriedades);
    }

    @Bean(CrecheBanco.LIQUIBASE)
    SpringLiquibase crecheLiquibase(@Qualifier(CrecheBanco.DATA_SOURCE) DataSource dataSource) {
        return FabricaBancoModulo.liquibase(dataSource, "classpath:db/creche/changelog-mestre.yaml");
    }

    @Bean(CrecheBanco.ENTITY_MANAGER_FACTORY)
    @DependsOn(CrecheBanco.LIQUIBASE)
    LocalContainerEntityManagerFactoryBean crecheEntityManagerFactory(
            @Qualifier(CrecheBanco.DATA_SOURCE) DataSource dataSource,
            @Qualifier("crechePropriedadesBanco") PropriedadesBanco propriedades) {
        return FabricaBancoModulo.entityManagerFactory(CrecheBanco.MODULO, dataSource, propriedades, CrecheBanco.PACOTE);
    }

    @Bean(CrecheBanco.TRANSACOES)
    JpaTransactionManager crecheTransactionManager(
            @Qualifier(CrecheBanco.ENTITY_MANAGER_FACTORY) EntityManagerFactory fabrica,
            @Qualifier(CrecheBanco.DATA_SOURCE) DataSource dataSource) {
        return FabricaBancoModulo.gerenciadorTransacoes(fabrica, dataSource);
    }

    @Bean(CrecheBanco.TEMPLATE_TRANSACAO)
    TransactionTemplate crecheTransactionTemplate(@Qualifier(CrecheBanco.TRANSACOES) PlatformTransactionManager tm) {
        return new TransactionTemplate(tm);
    }

    @Bean(CrecheBanco.JDBC)
    JdbcTemplate crecheJdbcTemplate(@Qualifier(CrecheBanco.DATA_SOURCE) DataSource dataSource) {
        return new JdbcTemplate(dataSource);
    }

    @Bean
    RegistroAcoes crecheRegistroAcoes(@Qualifier(CrecheBanco.JDBC) JdbcTemplate jdbc, JsonMapper json) {
        return new RegistroAcoes(jdbc, json);
    }

    @Bean
    ConfiguracaoFila crecheConfiguracaoFila(Environment ambiente) {
        return Binder.get(ambiente).bind("app.creche.fila", ConfiguracaoFila.class).orElseGet(ConfiguracaoFila::padrao);
    }

    @Bean
    FilaPersistente crecheFila(@Qualifier(CrecheBanco.JDBC) JdbcTemplate jdbc, JsonMapper json,
            @Qualifier("crecheConfiguracaoFila") ConfiguracaoFila configuracao) {
        return new FilaPersistente(jdbc, json, configuracao.maximoTentativas());
    }

    @Bean
    BloqueioAgendamento crecheBloqueioAgendamento(@Qualifier(CrecheBanco.JDBC) JdbcTemplate jdbc) {
        return new BloqueioAgendamento(jdbc);
    }

    @Bean
    ThreadPoolTaskExecutor crecheExecutorFila(@Qualifier("crecheConfiguracaoFila") ConfiguracaoFila configuracao) {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(configuracao.threads());
        executor.setMaxPoolSize(configuracao.threads());
        executor.setQueueCapacity(configuracao.lote() * 2);
        executor.setThreadNamePrefix("creche-fila-");
        return executor;
    }

    @Bean
    DespachanteFila crecheDespachante(@Qualifier("crecheFila") FilaPersistente fila,
            @Qualifier(CrecheBanco.TEMPLATE_TRANSACAO) TransactionTemplate transacao,
            @Qualifier("crecheExecutorFila") Executor executor,
            @Qualifier(CrecheBanco.MODULO) List<ProcessadorTarefa<?>> processadores,
            @Qualifier("crecheConfiguracaoFila") ConfiguracaoFila configuracao) {
        return new DespachanteFila(CrecheBanco.MODULO, fila, transacao, executor, processadores, configuracao.lote(),
                configuracao.prazoReserva(), configuracao.esperaBase());
    }
}

package br.gov.arquiteturagov.modulos.iptu.configuracao;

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
 * Banco de dados próprio do módulo IPTU ({@code app.bancos.iptu}).
 *
 * <p>Além das tabelas de negócio, o banco guarda a infraestrutura do módulo: trilha de ações, fila de
 * tarefas, bloqueios das rotinas agendadas e o histórico do Envers. Assim, tudo o que uma regra de
 * negócio grava participa da mesma transação.
 */
@Configuration
@EnableJpaRepositories(basePackages = IptuBanco.PACOTE,
        entityManagerFactoryRef = IptuBanco.ENTITY_MANAGER_FACTORY,
        transactionManagerRef = IptuBanco.TRANSACOES)
public class IptuBancoConfig {

    @Bean
    PropriedadesBanco iptuPropriedadesBanco(Environment ambiente) {
        return Binder.get(ambiente).bind("app.bancos.iptu", PropriedadesBanco.class)
                .orElseThrow(() -> new IllegalStateException("Configure app.bancos.iptu"));
    }

    @Bean(IptuBanco.DATA_SOURCE)
    DataSource iptuDataSource(@Qualifier("iptuPropriedadesBanco") PropriedadesBanco propriedades) {
        return FabricaBancoModulo.dataSource(IptuBanco.MODULO, propriedades);
    }

    @Bean(IptuBanco.LIQUIBASE)
    SpringLiquibase iptuLiquibase(@Qualifier(IptuBanco.DATA_SOURCE) DataSource dataSource) {
        return FabricaBancoModulo.liquibase(dataSource, "classpath:db/iptu/changelog-mestre.yaml");
    }

    @Bean(IptuBanco.ENTITY_MANAGER_FACTORY)
    @DependsOn(IptuBanco.LIQUIBASE)
    LocalContainerEntityManagerFactoryBean iptuEntityManagerFactory(
            @Qualifier(IptuBanco.DATA_SOURCE) DataSource dataSource,
            @Qualifier("iptuPropriedadesBanco") PropriedadesBanco propriedades) {
        return FabricaBancoModulo.entityManagerFactory(IptuBanco.MODULO, dataSource, propriedades, IptuBanco.PACOTE);
    }

    @Bean(IptuBanco.TRANSACOES)
    JpaTransactionManager iptuTransactionManager(
            @Qualifier(IptuBanco.ENTITY_MANAGER_FACTORY) EntityManagerFactory fabrica,
            @Qualifier(IptuBanco.DATA_SOURCE) DataSource dataSource) {
        return FabricaBancoModulo.gerenciadorTransacoes(fabrica, dataSource);
    }

    @Bean(IptuBanco.TEMPLATE_TRANSACAO)
    TransactionTemplate iptuTransactionTemplate(@Qualifier(IptuBanco.TRANSACOES) PlatformTransactionManager tm) {
        return new TransactionTemplate(tm);
    }

    @Bean(IptuBanco.JDBC)
    JdbcTemplate iptuJdbcTemplate(@Qualifier(IptuBanco.DATA_SOURCE) DataSource dataSource) {
        return new JdbcTemplate(dataSource);
    }

    @Bean
    RegistroAcoes iptuRegistroAcoes(@Qualifier(IptuBanco.JDBC) JdbcTemplate jdbc, JsonMapper json) {
        return new RegistroAcoes(jdbc, json);
    }

    @Bean
    ConfiguracaoFila iptuConfiguracaoFila(Environment ambiente) {
        return Binder.get(ambiente).bind("app.iptu.fila", ConfiguracaoFila.class).orElseGet(ConfiguracaoFila::padrao);
    }

    @Bean
    FilaPersistente iptuFila(@Qualifier(IptuBanco.JDBC) JdbcTemplate jdbc, JsonMapper json,
            @Qualifier("iptuConfiguracaoFila") ConfiguracaoFila configuracao) {
        return new FilaPersistente(jdbc, json, configuracao.maximoTentativas());
    }

    @Bean
    BloqueioAgendamento iptuBloqueioAgendamento(@Qualifier(IptuBanco.JDBC) JdbcTemplate jdbc) {
        return new BloqueioAgendamento(jdbc);
    }

    @Bean
    ThreadPoolTaskExecutor iptuExecutorFila(@Qualifier("iptuConfiguracaoFila") ConfiguracaoFila configuracao) {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(configuracao.threads());
        executor.setMaxPoolSize(configuracao.threads());
        executor.setQueueCapacity(configuracao.lote() * 2);
        executor.setThreadNamePrefix("iptu-fila-");
        return executor;
    }

    @Bean
    DespachanteFila iptuDespachante(@Qualifier("iptuFila") FilaPersistente fila,
            @Qualifier(IptuBanco.TEMPLATE_TRANSACAO) TransactionTemplate transacao,
            @Qualifier("iptuExecutorFila") Executor executor,
            @Qualifier(IptuBanco.MODULO) List<ProcessadorTarefa<?>> processadores,
            @Qualifier("iptuConfiguracaoFila") ConfiguracaoFila configuracao) {
        return new DespachanteFila(IptuBanco.MODULO, fila, transacao, executor, processadores, configuracao.lote(),
                configuracao.prazoReserva(), configuracao.esperaBase());
    }
}

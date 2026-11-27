package br.gov.arquiteturagov.plataforma.persistencia;

import java.util.HashMap;
import java.util.Map;

import javax.sql.DataSource;

import org.hibernate.boot.model.naming.PhysicalNamingStrategySnakeCaseImpl;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.orm.jpa.vendor.HibernateJpaVendorAdapter;

import com.zaxxer.hikari.HikariDataSource;

import jakarta.persistence.EntityManagerFactory;
import liquibase.integration.spring.SpringLiquibase;

/**
 * Monta os componentes de persistência de um módulo: pool de conexões, migrações, fábrica de
 * {@code EntityManager} e gerenciador de transações.
 *
 * <p>Cada módulo chama estes métodos na sua própria classe {@code *BancoConfig}. Assim, a fronteira de
 * dados fica explícita: um módulo só enxerga as entidades do próprio pacote, e os serviços declaram o
 * gerenciador de transações do banco que usam (por exemplo, {@code @Transactional(IptuBanco.TRANSACOES)}).
 * Não há banco "primário": uma anotação {@code @Transactional} sem qualificador falha na inicialização.
 */
public final class FabricaBancoModulo {

    private FabricaBancoModulo() {
    }

    public static HikariDataSource dataSource(String nomeModulo, PropriedadesBanco propriedades) {
        HikariDataSource dataSource = new HikariDataSource();
        dataSource.setPoolName("pool-" + nomeModulo);
        dataSource.setJdbcUrl(propriedades.url());
        dataSource.setUsername(propriedades.usuario());
        dataSource.setPassword(propriedades.senha());
        dataSource.setMaximumPoolSize(propriedades.tamanhoMaximoPool());
        dataSource.setMinimumIdle(1);
        dataSource.setConnectionTimeout(5_000);
        return dataSource;
    }

    /** Migrações do banco do módulo, executadas antes da validação do esquema pelo Hibernate. */
    public static SpringLiquibase liquibase(DataSource dataSource, String changelogMestre) {
        SpringLiquibase liquibase = new SpringLiquibase();
        liquibase.setDataSource(dataSource);
        liquibase.setChangeLog(changelogMestre);
        return liquibase;
    }

    public static LocalContainerEntityManagerFactoryBean entityManagerFactory(String nomeModulo, DataSource dataSource,
            PropriedadesBanco propriedades, String... pacotes) {
        LocalContainerEntityManagerFactoryBean fabrica = new LocalContainerEntityManagerFactoryBean();
        fabrica.setPersistenceUnitName(nomeModulo);
        fabrica.setDataSource(dataSource);
        fabrica.setPackagesToScan(pacotes);
        fabrica.setJpaVendorAdapter(new HibernateJpaVendorAdapter());

        Map<String, Object> hibernate = new HashMap<>();
        hibernate.put("hibernate.hbm2ddl.auto", propriedades.ddlAuto());
        hibernate.put("hibernate.physical_naming_strategy", PhysicalNamingStrategySnakeCaseImpl.class.getName());
        hibernate.put("hibernate.jdbc.time_zone", "UTC");
        hibernate.put("org.hibernate.envers.audit_table_suffix", "_aud");
        hibernate.put("org.hibernate.envers.store_data_at_delete", "true");
        fabrica.setJpaPropertyMap(hibernate);
        return fabrica;
    }

    public static JpaTransactionManager gerenciadorTransacoes(EntityManagerFactory fabrica, DataSource dataSource) {
        JpaTransactionManager gerenciador = new JpaTransactionManager(fabrica);
        // Permite que o JdbcTemplate do módulo (fila, auditoria, bloqueios) participe da mesma transação JPA.
        gerenciador.setDataSource(dataSource);
        return gerenciador;
    }
}

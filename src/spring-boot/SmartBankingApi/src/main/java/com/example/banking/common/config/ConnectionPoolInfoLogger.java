package com.example.banking.common.config;

import javax.sql.DataSource;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import com.zaxxer.hikari.HikariDataSource;

/**
 * Logs the connection pool settings once the application has started, so it is visible in
 * the logs which pool is in use and how it is sized.
 * <p>
 * Spring Boot auto-configures a {@link HikariDataSource} from the {@code spring.datasource.*}
 * properties; this class only reads it. {@link ApplicationRunner} beans run once, right after
 * startup.
 */
@Component
public class ConnectionPoolInfoLogger implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(ConnectionPoolInfoLogger.class);

    private final DataSource dataSource;

    /**
     * @param dataSource the pooled data source created by Spring Boot
     */
    public ConnectionPoolInfoLogger(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    /**
     * Logs the pool name and sizing, or the data source class if it is not HikariCP.
     *
     * @param args the application's command-line arguments (unused)
     */
    @Override
    public void run(ApplicationArguments args) {
        if (dataSource instanceof HikariDataSource hikari) {
            log.info("Connection pool '{}' ready: maxPoolSize={}, minIdle={}, connectionTimeout={}ms, "
                            + "leakDetectionThreshold={}ms",
                    hikari.getPoolName(), hikari.getMaximumPoolSize(), hikari.getMinimumIdle(),
                    hikari.getConnectionTimeout(), hikari.getLeakDetectionThreshold());
        } else {
            log.info("Data source in use: {}", dataSource.getClass().getName());
        }
    }
}

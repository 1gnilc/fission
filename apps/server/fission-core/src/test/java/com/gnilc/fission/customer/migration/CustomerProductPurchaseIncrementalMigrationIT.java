package com.gnilc.fission.customer.migration;

import com.gnilc.fission.support.SystemTestApplication;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.jdbc.JdbcTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.support.EncodedResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import javax.sql.DataSource;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase.Replace.NONE;

@JdbcTest
@ActiveProfiles("test")
@AutoConfigureTestDatabase(replace = NONE)
@ContextConfiguration(classes = SystemTestApplication.class)
@Testcontainers(disabledWithoutDocker = true)
@SuppressWarnings("resource")
class CustomerProductPurchaseIncrementalMigrationIT {
    private static final String CHANGESET =
            "sql/changeset/260826-22f66143/"
                    + "04_customer_product_purchase_qualification.sql";

    @Container
    @ServiceConnection
    private static final MySQLContainer<?> MYSQL = new MySQLContainer<>(
            DockerImageName.parse(System.getProperty(
                    "app.test.mysql.image", "mysql:8.4.0")))
            .withDatabaseName("fission_customer_product_purchase_migration_test")
            .withUsername("test")
            .withPassword("test");

    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private DataSource dataSource;

    @BeforeEach
    void createLegacySchema() throws Exception {
        runSql("""
                DROP TABLE IF EXISTS nv_customer_product_order;
                DROP TABLE IF EXISTS nv_customer;

                CREATE TABLE nv_customer (
                    id bigint NOT NULL AUTO_INCREMENT,
                    ever_deposited tinyint(1) NOT NULL DEFAULT 0,
                    PRIMARY KEY (id)
                );
                CREATE TABLE nv_customer_product_order (
                    id bigint NOT NULL AUTO_INCREMENT,
                    customer_id bigint NOT NULL,
                    start_time datetime(6) NOT NULL,
                    end_time datetime(6) NOT NULL,
                    PRIMARY KEY (id)
                );

                INSERT INTO nv_customer (id) VALUES (1), (2), (3);
                INSERT INTO nv_customer_product_order (
                    id, customer_id, start_time, end_time
                ) VALUES
                    (10, 1, '2025-01-01 00:00:00', '2025-01-02 00:00:00'),
                    (11, 2, '2026-01-01 00:00:00', '2027-01-01 00:00:00');
                """);
    }

    @Test
    void addsThePermanentMarkerAndBackfillsEveryHistoricalPurchaser()
            throws Exception {
        try (Connection connection = dataSource.getConnection()) {
            ScriptUtils.executeSqlScript(connection, new EncodedResource(
                    new ClassPathResource(CHANGESET), StandardCharsets.UTF_8));
        }

        assertThat(jdbc.queryForMap("""
                SELECT data_type, is_nullable, column_default
                  FROM information_schema.columns
                 WHERE table_schema = DATABASE()
                   AND table_name = 'nv_customer'
                   AND column_name = 'ever_purchased_product'
                """))
                .containsEntry("data_type", "tinyint")
                .containsEntry("is_nullable", "NO")
                .containsEntry("column_default", "0");
        assertThat(jdbc.queryForList("""
                SELECT ever_purchased_product
                  FROM nv_customer
                 ORDER BY id
                """, Boolean.class)).containsExactly(true, true, false);
    }

    private void runSql(String sql) throws Exception {
        try (Connection connection = dataSource.getConnection()) {
            ScriptUtils.executeSqlScript(connection, new EncodedResource(
                    new ByteArrayResource(sql.getBytes(StandardCharsets.UTF_8)),
                    StandardCharsets.UTF_8));
        }
    }
}

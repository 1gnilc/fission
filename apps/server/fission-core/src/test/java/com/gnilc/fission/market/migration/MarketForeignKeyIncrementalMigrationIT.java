package com.gnilc.fission.market.migration;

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
import org.springframework.jdbc.datasource.init.ScriptStatementFailedException;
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
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase.Replace.NONE;

@JdbcTest
@ActiveProfiles("test")
@AutoConfigureTestDatabase(replace = NONE)
@ContextConfiguration(classes = SystemTestApplication.class)
@Testcontainers(disabledWithoutDocker = true)
@SuppressWarnings("resource")
class MarketForeignKeyIncrementalMigrationIT {
    private static final String CHANGESET =
            "sql/changeset/260830-82011758/00_remove_market_foreign_keys.sql";

    @Container
    @ServiceConnection
    private static final MySQLContainer<?> MYSQL = new MySQLContainer<>(
            DockerImageName.parse(System.getProperty(
                    "app.test.mysql.image", "mysql:8.4.0")))
            .withDatabaseName("fission_market_fk_migration_test")
            .withUsername("test")
            .withPassword("test");

    @Autowired private JdbcTemplate jdbc;
    @Autowired private DataSource dataSource;

    @BeforeEach
    void createLegacyMarketSchema() throws Exception {
        runSql("""
                DROP TABLE IF EXISTS nv_customer_product_ledger;
                DROP TABLE IF EXISTS nv_customer_product_order;
                DROP TABLE IF EXISTS nv_product;
                DROP TABLE IF EXISTS nv_product_category;
                DROP TABLE IF EXISTS nv_customer;

                CREATE TABLE nv_customer (
                    id bigint NOT NULL,
                    PRIMARY KEY (id)
                ) ENGINE=InnoDB;
                CREATE TABLE nv_product_category (
                    id bigint NOT NULL,
                    PRIMARY KEY (id)
                ) ENGINE=InnoDB;
                CREATE TABLE nv_product (
                    id bigint NOT NULL,
                    category_id bigint NOT NULL,
                    PRIMARY KEY (id),
                    KEY idx_product_category (category_id),
                    CONSTRAINT fk_product_category FOREIGN KEY (category_id)
                        REFERENCES nv_product_category (id)
                ) ENGINE=InnoDB;
                CREATE TABLE nv_customer_product_order (
                    id bigint NOT NULL,
                    customer_id bigint NOT NULL,
                    product_id bigint NOT NULL,
                    PRIMARY KEY (id),
                    KEY idx_customer_product_order (customer_id, product_id),
                    CONSTRAINT fk_customer_product_order_customer
                        FOREIGN KEY (customer_id) REFERENCES nv_customer (id),
                    CONSTRAINT fk_customer_product_order_product
                        FOREIGN KEY (product_id) REFERENCES nv_product (id)
                ) ENGINE=InnoDB;
                CREATE TABLE nv_customer_product_ledger (
                    id bigint NOT NULL,
                    order_id bigint NOT NULL,
                    customer_id bigint NOT NULL,
                    product_id bigint NOT NULL,
                    PRIMARY KEY (id),
                    KEY idx_product_ledger_order (order_id),
                    KEY idx_product_ledger_customer (customer_id),
                    CONSTRAINT fk_product_ledger_order
                        FOREIGN KEY (order_id)
                        REFERENCES nv_customer_product_order (id),
                    CONSTRAINT fk_product_ledger_customer
                        FOREIGN KEY (customer_id) REFERENCES nv_customer (id),
                    CONSTRAINT fk_product_ledger_product
                        FOREIGN KEY (product_id) REFERENCES nv_product (id)
                ) ENGINE=InnoDB;

                INSERT INTO nv_customer VALUES (1);
                INSERT INTO nv_product_category VALUES (2);
                INSERT INTO nv_product VALUES (3, 2);
                INSERT INTO nv_customer_product_order VALUES (4, 1, 3);
                INSERT INTO nv_customer_product_ledger VALUES (5, 4, 1, 3);
                """);
    }

    @Test
    void removesEveryMarketForeignKeyWithoutRemovingRowsOrLookupIndexes()
            throws Exception {
        runScript(CHANGESET);

        assertThat(jdbc.queryForList("""
                SELECT constraint_name
                  FROM information_schema.referential_constraints
                 WHERE constraint_schema = DATABASE()
                 ORDER BY constraint_name
                """, String.class)).isEmpty();
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM nv_product", Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM nv_customer_product_order", Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM nv_customer_product_ledger", Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForList("""
                SELECT DISTINCT index_name
                  FROM information_schema.statistics
                 WHERE table_schema = DATABASE()
                   AND index_name <> 'PRIMARY'
                 ORDER BY index_name
                """, String.class)).contains(
                "idx_product_category",
                "idx_customer_product_order",
                "idx_customer_product_order_product",
                "idx_product_ledger_order",
                "idx_product_ledger_customer",
                "idx_product_ledger_product");
    }

    @Test
    void preflightRejectsABaselineMismatchBeforeDroppingAnyForeignKey() {
        jdbc.execute("""
                CREATE INDEX idx_product_ledger_product
                    ON nv_customer_product_ledger (product_id)
                """);

        assertThatThrownBy(() -> runScript(CHANGESET))
                .isInstanceOf(ScriptStatementFailedException.class);

        assertThat(jdbc.queryForList("""
                SELECT constraint_name
                  FROM information_schema.referential_constraints
                 WHERE constraint_schema = DATABASE()
                 ORDER BY constraint_name
                """, String.class)).containsExactly(
                "fk_customer_product_order_customer",
                "fk_customer_product_order_product",
                "fk_product_category",
                "fk_product_ledger_customer",
                "fk_product_ledger_order",
                "fk_product_ledger_product");
    }

    private void runScript(String path) throws Exception {
        try (Connection connection = dataSource.getConnection()) {
            ScriptUtils.executeSqlScript(connection, new EncodedResource(
                    new ClassPathResource(path), StandardCharsets.UTF_8));
        }
    }

    private void runSql(String sql) throws Exception {
        try (Connection connection = dataSource.getConnection()) {
            ScriptUtils.executeSqlScript(connection, new EncodedResource(
                    new ByteArrayResource(sql.getBytes(StandardCharsets.UTF_8)),
                    StandardCharsets.UTF_8));
        }
    }
}

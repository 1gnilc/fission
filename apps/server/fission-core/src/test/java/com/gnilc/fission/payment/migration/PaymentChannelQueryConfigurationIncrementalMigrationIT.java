package com.gnilc.fission.payment.migration;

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
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import javax.sql.DataSource;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase.Replace.NONE;

@JdbcTest
@ActiveProfiles("test")
@AutoConfigureTestDatabase(replace = NONE)
@ContextConfiguration(classes = SystemTestApplication.class)
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Testcontainers(disabledWithoutDocker = true)
@SuppressWarnings("resource")
class PaymentChannelQueryConfigurationIncrementalMigrationIT {
    private static final String MIGRATION_RESOURCE =
            "sql/changeset/260826-22f66143/01_payment_channel_query_configuration.sql";
    private static final String PREFLIGHT_BEGIN =
            "-- BEGIN PAYMENT CHANNEL QUERY CONFIGURATION MIGRATION PREFLIGHT";
    private static final String PREFLIGHT_END =
            "-- END PAYMENT CHANNEL QUERY CONFIGURATION MIGRATION PREFLIGHT";
    private static final String MIGRATION_BEGIN =
            "-- BEGIN PAYMENT CHANNEL QUERY CONFIGURATION MIGRATION";
    private static final String MIGRATION_END =
            "-- END PAYMENT CHANNEL QUERY CONFIGURATION MIGRATION";

    @Container
    @ServiceConnection
    private static final MySQLContainer<?> MYSQL = new MySQLContainer<>(
            DockerImageName.parse(System.getProperty(
                    "app.test.mysql.image", "mysql:8.4.0")))
            .withDatabaseName("fission_payment_channel_query_migration_test")
            .withUsername("test")
            .withPassword("test");

    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private DataSource dataSource;

    @BeforeEach
    void createLegacySchema() {
        runSql("""
                DROP TABLE IF EXISTS nv_payment_channel;

                CREATE TABLE nv_payment_channel (
                    id bigint NOT NULL AUTO_INCREMENT COMMENT 'Payment Channel ID',
                    del tinyint NOT NULL DEFAULT '0' COMMENT '逻辑删除标记',
                    create_time datetime(6) NOT NULL COMMENT '创建时间（UTC）',
                    update_time datetime(6) DEFAULT NULL COMMENT '更新时间（UTC）',
                    title varchar(100) NOT NULL COMMENT 'Payment Channel Title',
                    provider varchar(32) CHARACTER SET ascii COLLATE ascii_bin NOT NULL
                        COMMENT 'Payment Provider',
                    provider_channel_code varchar(191) CHARACTER SET utf8mb4
                        COLLATE utf8mb4_bin NOT NULL COMMENT 'Provider Channel Code',
                    mch_id varchar(191) CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL
                        COMMENT 'Merchant ID',
                    collection_endpoint varchar(2048) CHARACTER SET utf8mb4
                        COLLATE utf8mb4_bin NOT NULL COMMENT 'Collection Endpoint',
                    collection_secret varchar(4000) NOT NULL COMMENT 'Collection Secret',
                    transfer_endpoint varchar(2048) CHARACTER SET utf8mb4
                        COLLATE utf8mb4_bin NOT NULL COMMENT 'Transfer Endpoint',
                    transfer_secret varchar(4000) NOT NULL COMMENT 'Transfer Secret',
                    enabled tinyint(1) NOT NULL DEFAULT '1' COMMENT '启用状态',
                    available_balance decimal(19,2) DEFAULT NULL
                        COMMENT '最近一次成功查询的 Mch Available Balance',
                    PRIMARY KEY (id),
                    UNIQUE KEY uk_payment_channel_provider_code (
                        provider, provider_channel_code
                    ),
                    KEY idx_payment_channel_enabled (enabled),
                    CONSTRAINT ck_payment_channel_provider CHECK (
                        provider IN ('nekpay', 'watchpay')
                    )
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
                  COLLATE=utf8mb4_unicode_ci COMMENT='Payment Channel';
                """);
    }

    @Test
    void migratesLegacyPaymentChannelWithoutChangingExistingValues()
            throws Exception {
        String collectionEndpoint = "c".repeat(512);
        String collectionSecret = "s".repeat(512);
        String transferEndpoint = "t".repeat(512);
        String transferSecret = "x".repeat(512);
        seedChannel(collectionEndpoint, collectionSecret,
                transferEndpoint, transferSecret);

        migrate();

        assertThat(existingExecutionValues()).containsExactly(
                collectionEndpoint, collectionSecret,
                transferEndpoint, transferSecret);
        assertThat(columnLength("collection_endpoint")).isEqualTo(512L);
        assertThat(columnLength("collection_secret")).isEqualTo(512L);
        assertThat(columnLength("transfer_endpoint")).isEqualTo(512L);
        assertThat(columnLength("transfer_secret")).isEqualTo(512L);
        for (String column : List.of(
                "collection_order_query_endpoint",
                "collection_order_query_secret",
                "transfer_order_query_endpoint",
                "transfer_order_query_secret",
                "mch_balance_query_endpoint",
                "mch_balance_query_secret")) {
            assertThat(columnDefinition(column))
                    .as(column)
                    .containsEntry("data_type", "varchar")
                    .containsEntry("is_nullable", "YES")
                    .containsEntry("character_maximum_length", 512L);
        }
        assertThat(columnDefinition("priority"))
                .containsEntry("data_type", "int")
                .containsEntry("is_nullable", "NO")
                .containsEntry("column_default", "0");
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*)
                FROM nv_payment_channel
                WHERE id = 1
                  AND collection_order_query_endpoint IS NULL
                  AND collection_order_query_secret IS NULL
                  AND transfer_order_query_endpoint IS NULL
                  AND transfer_order_query_secret IS NULL
                  AND mch_balance_query_endpoint IS NULL
                  AND mch_balance_query_secret IS NULL
                  AND priority = 0
                """, Integer.class)).isEqualTo(1);

        assertThat(jdbc.update("""
                UPDATE nv_payment_channel
                SET collection_order_query_endpoint = ?,
                    collection_order_query_secret = ?,
                    transfer_order_query_endpoint = ?,
                    transfer_order_query_secret = ?,
                    mch_balance_query_endpoint = ?,
                    mch_balance_query_secret = ?,
                    priority = ?
                WHERE id = 1
                """,
                "https://provider.test/collection-query", "collection-query-secret",
                "https://provider.test/transfer-query", "transfer-query-secret",
                "https://provider.test/balance", "balance-secret", 7))
                .isEqualTo(1);
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*)
                FROM nv_payment_channel
                WHERE id = 1
                  AND collection_order_query_endpoint = ?
                  AND collection_order_query_secret = ?
                  AND transfer_order_query_endpoint = ?
                  AND transfer_order_query_secret = ?
                  AND mch_balance_query_endpoint = ?
                  AND mch_balance_query_secret = ?
                  AND priority = ?
                """, Integer.class,
                "https://provider.test/collection-query", "collection-query-secret",
                "https://provider.test/transfer-query", "transfer-query-secret",
                "https://provider.test/balance", "balance-secret", 7))
                .isEqualTo(1);
    }

    @Test
    void enforcesQueryCapabilityPairsAndNonNegativePriority() throws Exception {
        seedChannel("collection", "collection-secret",
                "transfer", "transfer-secret");
        migrate();

        assertThat(checkConstraintNames()).contains(
                "ck_payment_channel_collection_order_query",
                "ck_payment_channel_transfer_order_query",
                "ck_payment_channel_mch_balance_query",
                "ck_payment_channel_priority");
        assertPairConstraint(
                "collection_order_query_endpoint",
                "collection_order_query_secret");
        assertPairConstraint(
                "transfer_order_query_endpoint",
                "transfer_order_query_secret");
        assertPairConstraint(
                "mch_balance_query_endpoint",
                "mch_balance_query_secret");
        assertCheckConstraint(
                "UPDATE nv_payment_channel SET priority = -1 WHERE id = 1",
                "ck_payment_channel_priority");
        assertThat(jdbc.update(
                "UPDATE nv_payment_channel SET priority = 1 WHERE id = 1"))
                .isEqualTo(1);
    }

    @Test
    void preflightRejectsOverlongLegacyValueBeforePersistentDdl()
            throws Exception {
        seedChannel("c".repeat(513), "collection-secret",
                "transfer", "transfer-secret");
        String schemaBeforeMigration = showCreateTable();

        try (Connection connection = dataSource.getConnection()) {
            try {
                assertThatThrownBy(() -> executeSection(
                        connection, PREFLIGHT_BEGIN, PREFLIGHT_END))
                        .isInstanceOf(RuntimeException.class);
                assertThat(issueTypes(connection))
                        .containsExactly("COLLECTION_ENDPOINT_TOO_LONG");
            } finally {
                cleanupPreflightTables(connection);
            }
        }

        assertThat(showCreateTable()).isEqualTo(schemaBeforeMigration);
        assertThat(columnLength("collection_endpoint")).isEqualTo(2048L);
        assertThat(columnLength("collection_secret")).isEqualTo(4000L);
        assertThat(columnLength("transfer_endpoint")).isEqualTo(2048L);
        assertThat(columnLength("transfer_secret")).isEqualTo(4000L);
        assertThat(columnExists("collection_order_query_endpoint")).isFalse();
        assertThat(columnExists("priority")).isFalse();
    }

    private void seedChannel(
            String collectionEndpoint,
            String collectionSecret,
            String transferEndpoint,
            String transferSecret) {
        jdbc.update("""
                INSERT INTO nv_payment_channel (
                    id, del, create_time, title, provider,
                    provider_channel_code, mch_id,
                    collection_endpoint, collection_secret,
                    transfer_endpoint, transfer_secret, enabled
                ) VALUES (
                    1, 0, UTC_TIMESTAMP(6), 'Legacy Channel', 'nekpay',
                    'legacy-code', 'legacy-merchant', ?, ?, ?, ?, 1
                )
                """, collectionEndpoint, collectionSecret,
                transferEndpoint, transferSecret);
    }

    private void migrate() throws SQLException, IOException {
        try (Connection connection = dataSource.getConnection()) {
            executeSection(connection, PREFLIGHT_BEGIN, PREFLIGHT_END);
            executeSection(connection, MIGRATION_BEGIN, MIGRATION_END);
        }
    }

    private void assertPairConstraint(String endpointColumn, String secretColumn) {
        assertCheckConstraint(
                "UPDATE nv_payment_channel SET " + endpointColumn
                        + " = 'endpoint' WHERE id = 1",
                constraintName(endpointColumn));
        assertCheckConstraint(
                "UPDATE nv_payment_channel SET " + secretColumn
                        + " = 'secret' WHERE id = 1",
                constraintName(endpointColumn));
        assertThat(jdbc.update(
                "UPDATE nv_payment_channel SET " + endpointColumn
                        + " = 'endpoint', " + secretColumn
                        + " = 'secret' WHERE id = 1"))
                .isEqualTo(1);
        assertThat(jdbc.update(
                "UPDATE nv_payment_channel SET " + endpointColumn
                        + " = NULL, " + secretColumn
                        + " = NULL WHERE id = 1"))
                .isEqualTo(1);
    }

    private void assertCheckConstraint(String sql, String constraintName) {
        assertThatThrownBy(() -> jdbc.update(sql))
                .isInstanceOf(DataAccessException.class)
                .rootCause()
                .isInstanceOfSatisfying(SQLException.class, exception -> {
                    assertThat(exception.getErrorCode()).isEqualTo(3819);
                    assertThat(exception.getMessage()).contains(constraintName);
                });
    }

    private String constraintName(String endpointColumn) {
        return "ck_payment_channel_"
                + endpointColumn.substring(
                0, endpointColumn.length() - "_endpoint".length());
    }

    private List<String> existingExecutionValues() {
        return jdbc.queryForObject("""
                SELECT collection_endpoint, collection_secret,
                       transfer_endpoint, transfer_secret
                FROM nv_payment_channel
                WHERE id = 1
                """, (resultSet, rowNumber) -> List.of(
                resultSet.getString("collection_endpoint"),
                resultSet.getString("collection_secret"),
                resultSet.getString("transfer_endpoint"),
                resultSet.getString("transfer_secret")));
    }

    private List<String> checkConstraintNames() {
        return jdbc.queryForList("""
                SELECT constraint_name
                FROM information_schema.table_constraints
                WHERE constraint_schema = database()
                  AND table_name = 'nv_payment_channel'
                  AND constraint_type = 'CHECK'
                """, String.class);
    }

    private Long columnLength(String column) {
        return jdbc.queryForObject("""
                SELECT character_maximum_length
                FROM information_schema.columns
                WHERE table_schema = database()
                  AND table_name = 'nv_payment_channel'
                  AND column_name = ?
                """, Long.class, column);
    }

    private Map<String, Object> columnDefinition(String column) {
        return jdbc.queryForMap("""
                SELECT data_type, is_nullable,
                       character_maximum_length, column_default
                FROM information_schema.columns
                WHERE table_schema = database()
                  AND table_name = 'nv_payment_channel'
                  AND column_name = ?
                """, column);
    }

    private boolean columnExists(String column) {
        return Boolean.TRUE.equals(jdbc.queryForObject("""
                SELECT COUNT(*) > 0
                FROM information_schema.columns
                WHERE table_schema = database()
                  AND table_name = 'nv_payment_channel'
                  AND column_name = ?
                """, Boolean.class, column));
    }

    private String showCreateTable() {
        return jdbc.queryForObject(
                "SHOW CREATE TABLE nv_payment_channel",
                (resultSet, rowNumber) -> resultSet.getString(2));
    }

    private List<String> issueTypes(Connection connection) throws SQLException {
        List<String> result = new ArrayList<>();
        try (Statement statement = connection.createStatement();
             ResultSet rows = statement.executeQuery("""
                     SELECT issue_type
                     FROM payment_channel_query_migration_issue
                     ORDER BY issue_type
                     """)) {
            while (rows.next()) {
                result.add(rows.getString(1));
            }
        }
        return result;
    }

    private void cleanupPreflightTables(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute("""
                    DROP TEMPORARY TABLE IF EXISTS
                        payment_channel_query_migration_gate
                    """);
            statement.execute("""
                    DROP TEMPORARY TABLE IF EXISTS
                        payment_channel_query_migration_issue
                    """);
        }
    }

    private void executeSection(
            Connection connection,
            String beginMarker,
            String endMarker) throws IOException {
        String script = new ClassPathResource(MIGRATION_RESOURCE)
                .getContentAsString(StandardCharsets.UTF_8);
        List<String> lines = script.lines().toList();
        int begin = lines.indexOf(beginMarker);
        int end = lines.indexOf(endMarker);
        if (begin < 0 || end <= begin) {
            throw new IllegalStateException(
                    "Payment Channel query migration markers are missing");
        }
        String section = String.join("\n", lines.subList(begin + 1, end));
        ScriptUtils.executeSqlScript(connection, new EncodedResource(
                new ByteArrayResource(section.getBytes(StandardCharsets.UTF_8)),
                StandardCharsets.UTF_8));
    }

    private void runSql(String script) {
        try (Connection connection = dataSource.getConnection()) {
            ScriptUtils.executeSqlScript(connection, new EncodedResource(
                    new ByteArrayResource(script.getBytes(StandardCharsets.UTF_8)),
                    StandardCharsets.UTF_8));
        } catch (SQLException exception) {
            throw new IllegalStateException("Legacy migration fixture failed", exception);
        }
    }
}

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
class PaymentBankIncrementalMigrationIT {
    private static final String MIGRATION_RESOURCE =
            "sql/changeset/260826-22f66143/02_payment_provider_bank_code.sql";
    private static final String PREFLIGHT_BEGIN =
            "-- BEGIN PAYMENT BANK MIGRATION PREFLIGHT";
    private static final String PREFLIGHT_END =
            "-- END PAYMENT BANK MIGRATION PREFLIGHT";
    private static final String MIGRATION_BEGIN =
            "-- BEGIN PAYMENT BANK MIGRATION";
    private static final String MIGRATION_END =
            "-- END PAYMENT BANK MIGRATION";
    private static final String PERMISSION_MIGRATION_BEGIN =
            "-- BEGIN PAYMENT BANK PAGINATION PERMISSION MIGRATION";
    private static final String PERMISSION_MIGRATION_END =
            "-- END PAYMENT BANK PAGINATION PERMISSION MIGRATION";

    @Container
    @ServiceConnection
    private static final MySQLContainer<?> MYSQL = new MySQLContainer<>(
            DockerImageName.parse(System.getProperty(
                    "app.test.mysql.image", "mysql:8.4.0")))
            .withDatabaseName("fission_payment_bank_migration_test")
            .withUsername("test")
            .withPassword("test");

    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private DataSource dataSource;

    @BeforeEach
    void createLegacySchema() {
        runSql("""
                DROP TABLE IF EXISTS az_role_permission;
                DROP TABLE IF EXISTS az_permission;
                DROP TABLE IF EXISTS az_role;
                DROP TABLE IF EXISTS nv_payment_provider_bank_code;
                DROP TABLE IF EXISTS nv_payment_transaction;
                DROP TABLE IF EXISTS nv_payment_channel;
                DROP TABLE IF EXISTS nv_withdrawal_recipient_change_log;
                DROP TABLE IF EXISTS nv_withdrawal;
                DROP TABLE IF EXISTS nv_payment_bank;

                CREATE TABLE nv_payment_bank (
                    id bigint NOT NULL AUTO_INCREMENT,
                    del tinyint NOT NULL DEFAULT 0,
                    create_time datetime(6) NOT NULL,
                    update_time datetime(6) DEFAULT NULL,
                    name varchar(100) NOT NULL,
                    bank_code varchar(191) NOT NULL,
                    channel_tags varchar(4000) NOT NULL DEFAULT '',
                    enabled tinyint(1) NOT NULL DEFAULT 1,
                    PRIMARY KEY (id),
                    UNIQUE KEY uk_payment_bank_code (bank_code)
                );

                CREATE TABLE nv_withdrawal (
                    id bigint NOT NULL AUTO_INCREMENT,
                    customer_id bigint NOT NULL,
                    bank_code varchar(191) NOT NULL,
                    bank_name varchar(100) NOT NULL,
                    PRIMARY KEY (id)
                );

                CREATE TABLE nv_withdrawal_recipient_change_log (
                    id bigint NOT NULL AUTO_INCREMENT,
                    create_time datetime(6) NOT NULL,
                    withdrawal_id bigint NOT NULL,
                    reason varchar(500) NOT NULL,
                    before_bank_code varchar(191) NOT NULL,
                    before_bank_name varchar(100) NOT NULL,
                    before_account_holder varchar(100) NOT NULL,
                    before_account_number varchar(191) NOT NULL,
                    after_bank_code varchar(191) NOT NULL,
                    after_bank_name varchar(100) NOT NULL,
                    after_account_holder varchar(100) NOT NULL,
                    after_account_number varchar(191) NOT NULL,
                    PRIMARY KEY (id)
                );

                CREATE TABLE nv_payment_transaction (
                    id bigint NOT NULL AUTO_INCREMENT,
                    create_time datetime(6) NOT NULL,
                    type varchar(16) NOT NULL,
                    ref_id bigint NOT NULL,
                    operation varchar(16) NOT NULL,
                    transaction_no varchar(32) NOT NULL,
                    provider varchar(32) DEFAULT NULL,
                    provider_channel_code varchar(191) DEFAULT NULL,
                    PRIMARY KEY (id)
                );

                CREATE TABLE nv_payment_channel (
                    id bigint NOT NULL AUTO_INCREMENT,
                    provider varchar(32) NOT NULL,
                    PRIMARY KEY (id),
                    CONSTRAINT ck_payment_channel_provider CHECK (
                        provider IN ('nekpay', 'watchpay')
                    )
                );

                CREATE TABLE az_role (
                    id bigint NOT NULL AUTO_INCREMENT,
                    del tinyint NOT NULL DEFAULT 0,
                    create_time datetime(6) NOT NULL,
                    update_time datetime(6) DEFAULT NULL,
                    code varchar(320) NOT NULL,
                    name varchar(255) NOT NULL,
                    remark varchar(500) DEFAULT NULL,
                    built_in tinyint(1) NOT NULL DEFAULT 0,
                    PRIMARY KEY (id),
                    UNIQUE KEY uk_code (code)
                ) DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

                CREATE TABLE az_permission (
                    id bigint NOT NULL AUTO_INCREMENT,
                    del tinyint NOT NULL DEFAULT 0,
                    create_time datetime(6) NOT NULL,
                    update_time datetime(6) DEFAULT NULL,
                    code varchar(320) NOT NULL,
                    name varchar(255) NOT NULL,
                    target_identifier varchar(500) DEFAULT NULL,
                    target_qualifier varchar(100) DEFAULT NULL,
                    remark varchar(500) DEFAULT NULL,
                    public_access tinyint(1) NOT NULL DEFAULT 0,
                    built_in tinyint(1) NOT NULL DEFAULT 0,
                    PRIMARY KEY (id),
                    UNIQUE KEY uk_code (code)
                ) DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

                CREATE TABLE az_role_permission (
                    id bigint NOT NULL AUTO_INCREMENT,
                    del tinyint NOT NULL DEFAULT 0,
                    create_time datetime(6) NOT NULL,
                    update_time datetime(6) DEFAULT NULL,
                    role_id bigint NOT NULL,
                    permission_id bigint NOT NULL,
                    PRIMARY KEY (id)
                );

                INSERT INTO az_role (
                    id, del, create_time, code, name, built_in
                ) VALUES
                    (1, 0, UTC_TIMESTAMP(6), 'customer', 'Customer', 1),
                    (2, 0, UTC_TIMESTAMP(6), 'finance:manager',
                     'Finance Manager', 1),
                    (3, 0, UTC_TIMESTAMP(6), 'payment-bank:viewer',
                     'Payment Bank Viewer', 0);

                INSERT INTO az_permission (
                    id, del, create_time, code, name, target_identifier,
                    target_qualifier, public_access, built_in
                ) VALUES
                (
                    10, 0, UTC_TIMESTAMP(6),
                    'POST:/payment-bank/enabled',
                    'POST:/payment-bank/enabled',
                    '/payment-bank/enabled', 'POST', 0, 1
                ),
                (
                    11, 0, UTC_TIMESTAMP(6),
                    'POST:/payment-bank/list',
                    'POST:/payment-bank/list',
                    '/payment-bank/list', 'POST', 0, 1
                );

                INSERT INTO az_role_permission (
                    id, del, create_time, role_id, permission_id
                ) VALUES
                    (20, 0, UTC_TIMESTAMP(6), 1, 10),
                    (21, 0, UTC_TIMESTAMP(6), 3, 11);
                """);
    }

    @Test
    void migratesLegacyBankIdentityAndTransferSnapshots() throws Exception {
        seedBank(1L, "Access Bank", "NGR044");
        seedBank(2L, "Ecobank Nigeria", "NGR050");
        jdbc.update("""
                INSERT INTO nv_withdrawal (id, customer_id, bank_code, bank_name)
                VALUES (10, 7, 'NGR050', 'Ecobank Nigeria')
                """);
        jdbc.update("""
                INSERT INTO nv_withdrawal_recipient_change_log (
                    id, create_time, withdrawal_id, reason,
                    before_bank_code, before_bank_name,
                    before_account_holder, before_account_number,
                    after_bank_code, after_bank_name,
                    after_account_holder, after_account_number
                ) VALUES (
                    20, '2026-08-25 02:00:00', 10, 'repair',
                    'NGR044', 'Access Bank', 'Before', '1',
                    'NGR050', 'Ecobank Nigeria', 'After', '2'
                )
                """);
        jdbc.update("""
                INSERT INTO nv_payment_transaction (
                    id, create_time, type, ref_id, operation, transaction_no,
                    provider, provider_channel_code
                ) VALUES
                    (30, '2026-08-25 01:00:00', 'WITHDRAWAL', 10,
                     'TRANSFER', 'PT-MIGRATION-1', 'nekpay', '520'),
                    (31, '2026-08-25 03:00:00', 'WITHDRAWAL', 10,
                     'TRANSFER', 'PT-MIGRATION-2', 'nekpay', '520')
                """);
        jdbc.update("INSERT INTO nv_payment_channel (id, provider) VALUES (40, 'nekpay')");

        try (Connection connection = dataSource.getConnection()) {
            executeSection(connection, PREFLIGHT_BEGIN, PREFLIGHT_END);
            executeSection(connection, MIGRATION_BEGIN, MIGRATION_END);
        }

        assertThat(jdbc.queryForObject(
                "SELECT symbol FROM nv_payment_bank WHERE id = 1", String.class))
                .isEqualTo("ACCESSBANK");
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM nv_payment_provider_bank_code",
                Integer.class)).isEqualTo(4);
        assertThat(jdbc.queryForObject(
                "SELECT payment_bank_id FROM nv_withdrawal WHERE id = 10",
                Long.class)).isEqualTo(2L);
        assertThat(jdbc.queryForObject(
                "SELECT before_payment_bank_id "
                        + "FROM nv_withdrawal_recipient_change_log WHERE id = 20",
                Long.class)).isEqualTo(1L);
        assertThat(jdbc.queryForObject(
                "SELECT after_payment_bank_id "
                        + "FROM nv_withdrawal_recipient_change_log WHERE id = 20",
                Long.class)).isEqualTo(2L);
        assertThat(jdbc.queryForObject(
                "SELECT provider_bank_code FROM nv_payment_transaction WHERE id = 30",
                String.class)).isEqualTo("NGR044");
        assertThat(jdbc.queryForObject(
                "SELECT provider_bank_code FROM nv_payment_transaction WHERE id = 31",
                String.class)).isEqualTo("NGR050");
        assertThat(columnExists("nv_payment_bank", "bank_code")).isFalse();
        assertThat(columnExists("nv_payment_bank", "channel_tags")).isFalse();
        assertThat(columnExists("nv_withdrawal", "bank_code")).isFalse();
    }

    @Test
    void preflightListsDuplicateSymbolsBeforePersistentDdl() throws Exception {
        seedBank(1L, "Patrick Gold", "A");
        seedBank(2L, "PATRICK   GOLD", "B");

        try (Connection connection = dataSource.getConnection()) {
            try {
                assertThatThrownBy(() -> executeSection(
                        connection, PREFLIGHT_BEGIN, PREFLIGHT_END))
                        .isInstanceOf(RuntimeException.class);
                assertThat(issueTypes(connection)).contains("DUPLICATE_SYMBOL");
            } finally {
                cleanupPreflightTables(connection);
            }
        }

        assertThat(columnExists("nv_payment_bank", "symbol")).isFalse();
    }

    @Test
    void preflightListsUnmatchedWithdrawalAndTransferReferences() throws Exception {
        seedBank(1L, "Access Bank", "NGR044");
        jdbc.update("""
                INSERT INTO nv_withdrawal (id, customer_id, bank_code, bank_name)
                VALUES (10, 7, 'UNKNOWN', 'Unknown Bank')
                """);
        jdbc.update("""
                INSERT INTO nv_payment_transaction (
                    id, create_time, type, ref_id, operation, transaction_no,
                    provider, provider_channel_code
                ) VALUES (
                    30, '2026-08-25 01:00:00', 'WITHDRAWAL', 999,
                    'TRANSFER', 'PT-MIGRATION-2', 'nekpay', '520'
                )
                """);

        try (Connection connection = dataSource.getConnection()) {
            try {
                assertThatThrownBy(() -> executeSection(
                        connection, PREFLIGHT_BEGIN, PREFLIGHT_END))
                        .isInstanceOf(RuntimeException.class);
                assertThat(issueTypes(connection))
                        .contains("WITHDRAWAL_BANK_NOT_FOUND",
                                "TRANSFER_WITHDRAWAL_NOT_FOUND");
            } finally {
                cleanupPreflightTables(connection);
            }
        }

        assertThat(columnExists("nv_payment_bank", "symbol")).isFalse();
    }

    @Test
    void preflightRejectsAmbiguousAttemptAndRecipientChangeTime()
            throws Exception {
        seedBank(1L, "Access Bank", "NGR044");
        jdbc.update("""
                INSERT INTO nv_withdrawal (id, customer_id, bank_code, bank_name)
                VALUES (10, 7, 'NGR044', 'Access Bank')
                """);
        jdbc.update("""
                INSERT INTO nv_withdrawal_recipient_change_log (
                    id, create_time, withdrawal_id, reason,
                    before_bank_code, before_bank_name,
                    before_account_holder, before_account_number,
                    after_bank_code, after_bank_name,
                    after_account_holder, after_account_number
                ) VALUES (
                    20, '2026-08-25 01:00:00', 10, 'repair',
                    'NGR044', 'Access Bank', 'Before', '1',
                    'NGR044', 'Access Bank', 'After', '2'
                )
                """);
        jdbc.update("""
                INSERT INTO nv_payment_transaction (
                    id, create_time, type, ref_id, operation, transaction_no,
                    provider, provider_channel_code
                ) VALUES (
                    30, '2026-08-25 01:00:00', 'WITHDRAWAL', 10,
                    'TRANSFER', 'PT-MIGRATION-AMBIGUOUS', 'nekpay', '520'
                )
                """);

        try (Connection connection = dataSource.getConnection()) {
            try {
                assertThatThrownBy(() -> executeSection(
                        connection, PREFLIGHT_BEGIN, PREFLIGHT_END))
                        .isInstanceOf(RuntimeException.class);
                assertThat(issueTypes(connection)).contains(
                        "AMBIGUOUS_TRANSFER_RECIPIENT_CHANGE_TIME");
            } finally {
                cleanupPreflightTables(connection);
            }
        }

        assertThat(columnExists("nv_payment_bank", "symbol")).isFalse();
    }

    @Test
    void nonAsciiBankNameRequiresAndAcceptsAnExactRuntimeSymbolOverride()
            throws Exception {
        seedBank(1L, "第一银行", "CN001");

        try (Connection connection = dataSource.getConnection()) {
            try {
                assertThatThrownBy(() -> executeSection(
                        connection, PREFLIGHT_BEGIN, PREFLIGHT_END))
                        .isInstanceOf(RuntimeException.class);
                assertThat(issueTypes(connection))
                        .contains("BANK_SYMBOL_OVERRIDE_REQUIRED");
            } finally {
                cleanupPreflightTables(connection);
            }
        }

        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement()) {
            try {
                statement.execute("""
                        SET @payment_bank_symbol_overrides =
                            JSON_OBJECT('1', '第一银行')
                        """);
                executeSection(connection, PREFLIGHT_BEGIN, PREFLIGHT_END);
                executeSection(connection, MIGRATION_BEGIN, MIGRATION_END);
            } finally {
                statement.execute("SET @payment_bank_symbol_overrides = NULL");
            }
        }

        assertThat(jdbc.queryForObject(
                "SELECT symbol FROM nv_payment_bank WHERE id = 1", String.class))
                .isEqualTo("第一银行");
    }

    @Test
    void replacesCustomerBankListPermissionAndGrantsAdminPagePermission()
            throws Exception {
        try (Connection connection = dataSource.getConnection()) {
            executeSection(connection,
                    PERMISSION_MIGRATION_BEGIN, PERMISSION_MIGRATION_END);
        }

        assertThat(jdbc.queryForObject("""
                SELECT del
                FROM az_permission
                WHERE code = 'POST:/payment-bank/enabled'
                """, Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*)
                FROM az_role_permission binding
                JOIN az_permission permission
                  ON permission.id = binding.permission_id
                WHERE permission.code = 'POST:/payment-bank/enabled'
                  AND binding.del = 0
                """, Integer.class)).isZero();
        assertThat(activeRolePermissionCount(
                "customer", "POST:/payment-bank/enabled/page"))
                .isEqualTo(1);
        assertThat(activeRolePermissionCount(
                "finance:manager", "POST:/payment-bank/page"))
                .isEqualTo(1);
        assertThat(activeRolePermissionCount(
                "payment-bank:viewer", "POST:/payment-bank/list"))
                .isEqualTo(1);
        assertThat(activeRolePermissionCount(
                "payment-bank:viewer", "POST:/payment-bank/page"))
                .isEqualTo(1);
    }

    private void seedBank(Long id, String name, String bankCode) {
        jdbc.update("""
                INSERT INTO nv_payment_bank (
                    id, del, create_time, name, bank_code, channel_tags, enabled
                ) VALUES (?, 0, UTC_TIMESTAMP(6), ?, ?, '', 1)
                """, id, name, bankCode);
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
            throw new IllegalStateException("Payment Bank migration markers are missing");
        }
        String section = String.join("\n", lines.subList(begin + 1, end));
        ScriptUtils.executeSqlScript(connection, new EncodedResource(
                new ByteArrayResource(section.getBytes(StandardCharsets.UTF_8)),
                StandardCharsets.UTF_8));
    }

    private List<String> issueTypes(Connection connection) throws SQLException {
        List<String> result = new ArrayList<>();
        try (Statement statement = connection.createStatement();
             ResultSet rows = statement.executeQuery(
                     "SELECT issue_type FROM payment_bank_migration_issue")) {
            while (rows.next()) {
                result.add(rows.getString(1));
            }
        }
        return result;
    }

    private void cleanupPreflightTables(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute("DROP TEMPORARY TABLE IF EXISTS payment_bank_migration_gate");
            statement.execute("DROP TEMPORARY TABLE IF EXISTS payment_bank_migration_issue");
        }
    }

    private boolean columnExists(String table, String column) {
        return Boolean.TRUE.equals(jdbc.queryForObject("""
                SELECT COUNT(*) > 0
                  FROM information_schema.columns
                 WHERE table_schema = database()
                   AND table_name = ?
                   AND column_name = ?
                """, Boolean.class, table, column));
    }

    private Integer activeRolePermissionCount(
            String roleCode, String permissionCode) {
        return jdbc.queryForObject("""
                SELECT COUNT(*)
                FROM az_role_permission binding
                JOIN az_role role ON role.id = binding.role_id
                JOIN az_permission permission
                  ON permission.id = binding.permission_id
                WHERE role.code = ?
                  AND role.del = 0
                  AND permission.code = ?
                  AND permission.del = 0
                  AND binding.del = 0
                """, Integer.class, roleCode, permissionCode);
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
